/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.eclipse.collections.api.tuple.Pair;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDefinition;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachField;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParseResult;
import picocli.CommandLine.TypeConversionException;

/**
 * The command of one approach, built from its {@link ApproachDefinition}: one option per annotated field (plus {@value InputKind#MODEL_FORMAT_OPTION} for the
 * architecture model) and the {@link CommonOptions}. Each run uses a new descriptor instance; problems reported by {@link ApproachDescriptor#validate()} are
 * usage errors, detected before the output directory is created. The output directory is created only after the runner has been set up, so input errors
 * detected there leave no directory behind.
 */
final class ApproachCommand implements Callable<Integer> {
    private static final Logger logger = LoggerFactory.getLogger(ApproachCommand.class);

    /** The model formats an architecture model can have; {@link ModelFormat#ACM} is a code model. */
    static final ImmutableList<ModelFormat> MODEL_FORMATS = Lists.immutable.of(ModelFormat.values()).reject(format -> format == ModelFormat.ACM);

    private static final String CODE_MODEL_EXTENSION = ".acm";

    private final ApproachDefinition definition;
    private final PrintWriter out;
    private final PrintWriter err;
    private final ConfigurationLoader configurationLoader;
    private final CommonOptions commonOptions = new CommonOptions();
    private final ImmutableList<FieldOption> fieldOptions;
    private final OptionSpec modelFormat;

    /**
     * Creates the command of an approach.
     *
     * @param definition          the approach
     * @param out                 the standard output
     * @param err                 the standard error
     * @param configurationLoader the loader of the additional configuration
     */
    ApproachCommand(ApproachDefinition definition, PrintWriter out, PrintWriter err, ConfigurationLoader configurationLoader) {
        this.definition = definition;
        this.out = out;
        this.err = err;
        this.configurationLoader = configurationLoader;
        this.fieldOptions = definition.fields().collect(field -> new FieldOption(field, createOption(field)));
        boolean modelRequired = definition.input(InputKind.ARCHITECTURE_MODEL).map(ApproachField::isRequired).orElse(false);
        this.modelFormat = OptionSpec.builder(InputKind.MODEL_FORMAT_OPTION)
                .paramLabel("<format>")
                .type(ModelFormat.class)
                .converters(enumConverter(MODEL_FORMATS))
                .required(modelRequired)
                .description(InputKind.MODEL_FORMAT_DESCRIPTION + choices(MODEL_FORMATS))
                .build();
    }

    /**
     * Creates the specification of this command.
     *
     * @return the command specification
     */
    CommandSpec spec() {
        CommandSpec spec = CommandSpec.wrapWithoutInspection(this).name(this.definition.name());
        spec.usageMessage().description(escape(this.definition.description())).sortOptions(false).sortSynopsis(false);
        for (FieldOption fieldOption : this.fieldOptions) {
            spec.addOption(fieldOption.option());
            if (fieldOption.field().isInput() && fieldOption.field().inputKind() == InputKind.ARCHITECTURE_MODEL) {
                spec.addOption(this.modelFormat);
            }
        }
        this.commonOptions.addTo(spec);
        ArdocoCli.addHelpOption(spec);
        return spec;
    }

    @Override
    public Integer call() {
        String projectName = this.commonOptions.projectName();
        ApproachDescriptor descriptor = this.definition.newInstance();
        this.setFields(descriptor);
        ImmutableList<String> problems = descriptor.validate();
        if (problems.notEmpty()) {
            throw new InvalidInputException(problems.makeString(System.lineSeparator()));
        }
        ImmutableSortedMap<String, String> configuration = this.configurationLoader.load(this.commonOptions.configFile(), this.commonOptions.overrides());
        for (String key : this.configurationLoader.unknownKeys(configuration)) {
            this.err.println("Warning: unknown configuration key '" + key + "' (no configurable field has this key)");
        }
        Path outputDirectory = this.commonOptions.checkOutputDirectory().toAbsolutePath();

        ArdocoRunner runner;
        try {
            runner = descriptor.create(projectName, configuration, outputDirectory);
        } catch (IllegalArgumentException e) {
            // The runners reject invalid input (e.g., an empty documentation) while they are set up
            throw new InvalidInputException(e.getMessage() == null ? e.toString() : e.getMessage(), e);
        } catch (RuntimeException e) {
            return this.fail(this.definition.name() + " failed: " + e, e);
        }
        // Created only now, so that input errors detected while setting up the runner leave nothing behind
        this.commonOptions.createOutputDirectory();
        MutableSortedMap<Path, FileTime> filesBefore = this.listFiles(outputDirectory);
        ArdocoResult result;
        try {
            if (!runner.isSetUp()) {
                return this.fail("The runner of " + this.definition.name() + " could not be set up", null);
            }
            result = runner.run();
        } catch (RuntimeException e) {
            return this.fail(this.definition.name() + " failed: " + e, e);
        }
        if (result == null) {
            return this.fail(this.definition.name() + " did not produce a result", null);
        }

        ImmutableList<Path> written = this.writtenFiles(outputDirectory, filesBefore);
        if (written.isEmpty()) {
            return this.fail(this.definition.name() + " finished, but wrote no result files to " + outputDirectory, null);
        }
        this.printWrittenFiles(outputDirectory, written);
        return ArdocoCli.EXIT_SUCCESS;
    }

    private void setFields(ApproachDescriptor descriptor) {
        ParseResult parseResult = this.commonOptions.parseResult();
        ArchitectureInput architectureInput = null;
        for (FieldOption fieldOption : this.fieldOptions) {
            ApproachField field = fieldOption.field();
            OptionSpec option = fieldOption.option();
            if (!parseResult.hasMatchedOption(option)) {
                continue;
            }
            Object value = option.getValue();
            if (field.isInput()) {
                value = this.inputValue(field.inputKind(), option);
                if (value instanceof ArchitectureInput input) {
                    architectureInput = input;
                }
            }
            field.set(descriptor, value);
        }
        if (architectureInput == null && parseResult.hasMatchedOption(this.modelFormat)) {
            throw new InvalidInputException(InputKind.MODEL_FORMAT_OPTION + " requires " + String.join("/", InputKind.ARCHITECTURE_MODEL.optionNames()));
        }
    }

    private Object inputValue(InputKind inputKind, OptionSpec option) {
        Path path = option.<Path>getValue().toAbsolutePath().normalize();
        return switch (inputKind) {
            case TEXT -> requireReadableFile(path, "Documentation");
            case ARCHITECTURE_MODEL -> new ArchitectureInput(requireReadableFile(path, "Architecture model"), this.requireModelFormat());
            case CODE -> requireCode(path);
        };
    }

    private ModelFormat requireModelFormat() {
        ModelFormat format = this.modelFormat.getValue();
        if (format == null || !this.commonOptions.parseResult().hasMatchedOption(this.modelFormat)) {
            throw new InvalidInputException("Missing " + InputKind.MODEL_FORMAT_OPTION + " for the architecture model" + choices(MODEL_FORMATS));
        }
        return format;
    }

    private static Path requireReadableFile(Path path, String description) {
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new InvalidInputException(description + " " + path + " does not exist or is not a readable file");
        }
        return path;
    }

    private static Path requireCode(Path path) {
        if (Files.isDirectory(path)) {
            if (!Files.isReadable(path)) {
                throw new InvalidInputException("Code directory " + path + " is not readable");
            }
            return path;
        }
        if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(CODE_MODEL_EXTENSION)) {
            throw new InvalidInputException("Code " + path + " must be a directory or a code model file (" + CODE_MODEL_EXTENSION + ")");
        }
        return requireReadableFile(path, "Code model");
    }

    private int fail(String message, @Nullable Exception exception) {
        this.err.println("Error: " + message);
        this.err.flush();
        if (exception != null) {
            logger.debug("Stack trace of the failure", exception);
        }
        return ArdocoCli.EXIT_FAILURE;
    }

    private ImmutableList<Path> writtenFiles(Path outputDirectory, MutableSortedMap<Path, FileTime> filesBefore) {
        return this.listFiles(outputDirectory)
                .keyValuesView()
                .reject(file -> file.getTwo().equals(filesBefore.get(file.getOne())))
                .collect(Pair::getOne, Lists.mutable.<Path>empty())
                .toSortedList()
                .toImmutable();
    }

    private void printWrittenFiles(Path outputDirectory, ImmutableList<Path> written) {
        this.out.println("Results written to " + outputDirectory + ":");
        for (Path file : written) {
            this.out.println("  " + outputDirectory.relativize(file));
        }
        this.out.flush();
    }

    /**
     * Lists the regular files directly in the directory with their modification times; approaches write only there. Problems while listing are reported as
     * warnings, as they must not fail the run.
     */
    private MutableSortedMap<Path, FileTime> listFiles(Path directory) {
        MutableSortedMap<Path, FileTime> files = SortedMaps.mutable.empty();
        try (Stream<Path> children = Files.list(directory)) {
            for (Path child : (Iterable<Path>) children::iterator) {
                this.recordModificationTime(files, directory, child);
            }
        } catch (IOException | UncheckedIOException e) {
            this.warnListing(directory, e);
        }
        return files;
    }

    private void recordModificationTime(MutableSortedMap<Path, FileTime> files, Path directory, Path child) {
        if (!Files.isRegularFile(child)) {
            return;
        }
        try {
            files.put(child, Files.getLastModifiedTime(child));
        } catch (IOException e) {
            this.warnListing(directory, e);
        }
    }

    private void warnListing(Path directory, Exception e) {
        this.err.println("Warning: cannot list the files in " + directory + ": " + e);
    }

    private static OptionSpec createOption(ApproachField field) {
        OptionSpec.Builder builder = OptionSpec.builder(field.optionNames().toArray(new String[0])).required(field.isRequired());
        String description = escape(field.description());
        if (field.isInput()) {
            builder.type(Path.class).paramLabel(field.inputKind() == InputKind.CODE ? "<path>" : "<file>");
        } else if (field.isList()) {
            builder.type(List.class).auxiliaryTypes(field.elementType()).splitRegex(",").paramLabel("<" + field.name() + ">");
            description += "; repeatable, comma-separated";
        } else if (field.type() == Boolean.class) {
            builder.type(field.type()).arity("0..1").paramLabel("<true|false>");
        } else {
            builder.type(field.type()).paramLabel("<" + field.name() + ">");
        }
        if (field.isEnum()) {
            builder.converters(enumConverter(field.enumConstants()));
            description += choices(field.enumConstants());
        }
        String defaultValue = defaultText(field);
        if (defaultValue != null) {
            description += " (default: " + escape(defaultValue) + ")";
        }
        return builder.description(description).build();
    }

    private static @Nullable String defaultText(ApproachField field) {
        Object value = field.defaultValue();
        if (field.isRequired() || value == null) {
            return null;
        }
        if (value instanceof List<?> list) {
            MutableList<String> elements = Lists.mutable.empty();
            for (Object element : list) {
                elements.add(element instanceof Enum<?> constant ? constant.name() : String.valueOf(element));
            }
            return elements.isEmpty() ? null : elements.makeString(",");
        }
        return value instanceof Enum<?> constant ? constant.name() : value.toString();
    }

    static String choices(ImmutableList<? extends Enum<?>> constants) {
        return " (choices: " + constants.collect(Enum::name).makeString(", ") + "; case-insensitive)";
    }

    static ITypeConverter<Enum<?>> enumConverter(ImmutableList<? extends Enum<?>> constants) {
        return value -> {
            Enum<?> constant = constants.detect(candidate -> candidate.name().equalsIgnoreCase(value.trim()));
            if (constant == null) {
                throw new TypeConversionException("'" + value + "' is not one of " + constants.collect(Enum::name).makeString(", "));
            }
            return constant;
        };
    }

    /** Escapes text for picocli's usage help, which formats descriptions with {@link String#format(String, Object...)}. */
    private static String escape(String text) {
        return text.replace("%", "%%");
    }

    private record FieldOption(ApproachField field, OptionSpec option) {
    }
}
