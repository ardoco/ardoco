/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel.CodeModelDto;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.dto.ArchitectureModelDto;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.ArchitectureExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.listing.ComponentListingArchitectureExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.pcm.PcmExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.uml.UmlExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.AllLanguagesExtractor;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import tools.jackson.core.JacksonException;

/**
 * The command group {@code ardoco extract}: converts source code into code models ({@code .acm}), which the approaches read with {@code -c}, and
 * architecture models into architecture model JSON for other ARDoCo tools (the approaches do not read it). It replaces the former CodeModelExtractorCLI and
 * writes the same files.
 */
final class ExtractCommand {
    /** The name of the subcommand that extracts a code model. */
    static final String CODE = "code";
    /** The name of the subcommand that extracts an architecture model. */
    static final String ARCHITECTURE = "architecture";

    private static final Logger logger = LoggerFactory.getLogger(ExtractCommand.class);

    private ExtractCommand() {
        throw new IllegalAccessError("Utility class");
    }

    /**
     * Creates the specification of the command group.
     *
     * @param out the standard output
     * @param err the standard error
     * @return the command specification
     */
    static CommandSpec spec(PrintWriter out, PrintWriter err) {
        CommandSpec spec = CommandSpec.create().name(ArdocoCli.EXTRACT_COMMAND);
        ArdocoCli.addHelpOption(spec);
        spec.usageMessage()
                .description("Extracts code models (.acm, for -c) and architecture models (JSON) to files")
                .synopsisSubcommandLabel("COMMAND")
                .commandListHeading("%nCommands:%n");
        spec.addSubcommand(CODE, new CodeCommand(out, err).spec());
        spec.addSubcommand(ARCHITECTURE, new ArchitectureCommand(out, err).spec());
        return spec;
    }

    private static OptionSpec outputOption(String description) {
        return OptionSpec.builder("-o", "--output").paramLabel("<file>").type(Path.class).required(true).description(description).build();
    }

    private static OptionSpec verboseOption() {
        return OptionSpec.builder(CommonOptions.VERBOSE_OPTION).arity("0").type(boolean.class).description("Log debug messages").build();
    }

    private static Path requireInput(OptionSpec option) {
        Path path = option.<Path>getValue();
        if (path == null) {
            throw new IllegalStateException("Option " + option.longestName() + " has not been parsed");
        }
        return path.toAbsolutePath().normalize();
    }

    /** Checks the destination before anything is extracted. */
    private static Path requireDestination(OptionSpec option) {
        Path destination = requireInput(option);
        if (Files.isDirectory(destination)) {
            throw new InvalidInputException("Output " + destination + " is a directory, but a file is expected");
        }
        return destination;
    }

    /**
     * Runs the extraction and writes the model to the destination. The extractors log and swallow write errors, so the model is written to a temporary file
     * next to the destination, which replaces the destination only if it can be read back as model.
     *
     * @param out             the standard output
     * @param err             the standard error
     * @param what            the kind of model, used in messages
     * @param destination     the file to write the model to
     * @param extractAndWrite extracts the model and writes it to the given file
     * @param modelType       the type that the written file is read back as
     * @return the exit code
     */
    static int extract(PrintWriter out, PrintWriter err, String what, Path destination, Consumer<Path> extractAndWrite, Class<?> modelType) {
        Path parent = destination.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new InvalidInputException("Cannot create the directory " + parent + ": " + e.getMessage(), e);
            }
        }
        String failure = "Extracting the " + what + " failed: ";
        Path temporary = null;
        try {
            // Not Files.createTempFile: it creates files that only the owner can read, unlike the files the extractors create
            temporary = destination.resolveSibling("." + destination.getFileName() + ".tmp");
            extractAndWrite.accept(temporary);
            if (!Files.exists(temporary) || Files.size(temporary) == 0) {
                return fail(err, failure + "nothing was written", null);
            }
            JacksonException malformed = findMalformation(temporary, modelType);
            if (malformed != null) {
                return fail(err, failure + "the written file is incomplete or malformed: " + malformed.getOriginalMessage(), malformed);
            }
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            temporary = null;
        } catch (IOException e) {
            return fail(err, "Writing the " + what + " to " + destination + " failed: " + e, e);
        } catch (RuntimeException e) {
            return fail(err, failure + e, e);
        } finally {
            deleteQuietly(temporary);
        }
        out.println(capitalize(what) + " written to " + destination);
        out.flush();
        return ArdocoCli.EXIT_SUCCESS;
    }

    private static @Nullable JacksonException findMalformation(Path file, Class<?> modelType) {
        try {
            JsonHandling.createObjectMapper().readValue(file.toFile(), modelType);
            return null;
        } catch (JacksonException e) {
            return e;
        }
    }

    private static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static void deleteQuietly(@Nullable Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            logger.debug("Cannot delete the temporary file {}", file, e);
        }
    }

    private static int fail(PrintWriter err, String message, @Nullable Exception exception) {
        err.println("Error: " + message);
        err.flush();
        if (exception != null) {
            logger.debug("Stack trace of the failure", exception);
        }
        return ArdocoCli.EXIT_FAILURE;
    }

    /** {@code ardoco extract code}: the code model of a source code directory, as written by the code model extractor. */
    private static final class CodeCommand implements Callable<Integer> {
        private final PrintWriter out;
        private final PrintWriter err;
        private final OptionSpec code = OptionSpec.builder(InputKind.CODE.optionNames().toArray(new String[0]))
                .paramLabel("<directory>")
                .type(Path.class)
                .required(true)
                .description("Source code directory")
                .build();
        private final OptionSpec output = outputOption("File to write the code model to (.acm); parent directories are created");
        private final OptionSpec verbose = verboseOption();

        CodeCommand(PrintWriter out, PrintWriter err) {
            this.out = out;
            this.err = err;
        }

        CommandSpec spec() {
            CommandSpec spec = CommandSpec.wrapWithoutInspection(this).name(CODE);
            spec.usageMessage().description("Extracts the code model of a source code directory.").sortOptions(false).sortSynopsis(false);
            spec.addOption(this.code);
            spec.addOption(this.output);
            spec.addOption(this.verbose);
            ArdocoCli.addHelpOption(spec);
            return spec;
        }

        @Override
        public Integer call() {
            Path directory = requireInput(this.code);
            if (!Files.isDirectory(directory) || !Files.isReadable(directory)) {
                throw new InvalidInputException("Code " + directory + " does not exist or is not a readable directory");
            }
            Path destination = requireDestination(this.output);
            return extract(this.out, this.err, "code model", destination, file -> {
                AllLanguagesExtractor extractor = new AllLanguagesExtractor(new CodeItemRepository(), directory.toString(),
                        Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES);
                CodeModel model = extractor.extractModel();
                extractor.writeOutCodeModel(model, file.toFile());
            }, CodeModelDto.class);
        }
    }

    /** {@code ardoco extract architecture}: the architecture model of a PCM, UML, or component listing file, as written by the code model extractor. */
    private static final class ArchitectureCommand implements Callable<Integer> {
        private final PrintWriter out;
        private final PrintWriter err;
        private final OptionSpec model = OptionSpec.builder(InputKind.ARCHITECTURE_MODEL.optionNames().toArray(new String[0]))
                .paramLabel("<file>")
                .type(Path.class)
                .required(true)
                .description(InputKind.ARCHITECTURE_MODEL.defaultDescription())
                .build();
        private final OptionSpec modelFormat = OptionSpec.builder(InputKind.MODEL_FORMAT_OPTION)
                .paramLabel("<format>")
                .type(ModelFormat.class)
                .converters(ApproachCommand.enumConverter(ApproachCommand.MODEL_FORMATS))
                .required(true)
                .description(InputKind.MODEL_FORMAT_DESCRIPTION + ApproachCommand.choices(ApproachCommand.MODEL_FORMATS))
                .build();
        private final OptionSpec output = outputOption("File to write the architecture model to (JSON); parent directories are created");
        private final OptionSpec verbose = verboseOption();

        ArchitectureCommand(PrintWriter out, PrintWriter err) {
            this.out = out;
            this.err = err;
        }

        CommandSpec spec() {
            CommandSpec spec = CommandSpec.wrapWithoutInspection(this).name(ARCHITECTURE);
            spec.usageMessage().description("Extracts the architecture model of a PCM, UML, or component listing file.").sortOptions(false).sortSynopsis(false);
            spec.addOption(this.model);
            spec.addOption(this.modelFormat);
            spec.addOption(this.output);
            spec.addOption(this.verbose);
            ArdocoCli.addHelpOption(spec);
            return spec;
        }

        @Override
        public Integer call() {
            Path modelFile = requireInput(this.model);
            if (!Files.isRegularFile(modelFile) || !Files.isReadable(modelFile)) {
                throw new InvalidInputException("Architecture model " + modelFile + " does not exist or is not a readable file");
            }
            ModelFormat format = this.modelFormat.getValue();
            Path destination = requireDestination(this.output);
            return extract(this.out, this.err, "architecture model", destination, file -> {
                ArchitectureExtractor extractor = createExtractor(format, modelFile);
                ArchitectureModel architectureModel = extractor.extractModel();
                extractor.writeOutArchitectureModel(architectureModel, file.toFile());
            }, ArchitectureModelDto.class);
        }

        private static ArchitectureExtractor createExtractor(ModelFormat format, Path modelFile) {
            String path = modelFile.toString();
            Metamodel metamodel = Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES;
            return switch (format) {
                case PCM -> new PcmExtractor(path, metamodel);
                case UML -> new UmlExtractor(path, metamodel);
                case COMPONENT_LISTING -> new ComponentListingArchitectureExtractor(path, metamodel);
                case ACM -> throw new InvalidInputException("Unsupported architecture model format " + format);
            };
        }
    }
}
