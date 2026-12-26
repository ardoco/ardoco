/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParseResult;

/**
 * The options shared by all approach commands: project name, output directory, configuration, and verbosity. Create one instance per command; the values
 * are available after parsing.
 */
final class CommonOptions {
    /** The option that enables debug logging. {@link ArdocoCli#main(String[])} reads it before the first logger is created. */
    static final String VERBOSE_OPTION = "--verbose";

    private static final Pattern INVALID_NAME_CHARACTERS = Pattern.compile("[/\\\\<>:\"|?*\\p{Cntrl}]");

    private final OptionSpec name = OptionSpec.builder("-n", "--name")
            .paramLabel("<project>")
            .type(String.class)
            .required(true)
            .description("Name of the project, used in the analysis and in the names of the result files")
            .build();
    private final OptionSpec output = OptionSpec.builder("-o", "--output")
            .paramLabel("<directory>")
            .type(Path.class)
            .required(true)
            .description("Directory for the results; created if missing")
            .build();
    private final OptionSpec config = OptionSpec.builder("--config")
            .paramLabel("<file>")
            .type(Path.class)
            .description("Configuration file with one entry 'Class::field=value' per line (see 'ardoco config defaults')")
            .build();
    private final OptionSpec overrides = OptionSpec.builder("-C")
            .paramLabel("<key=value>")
            .type(List.class)
            .auxiliaryTypes(String.class)
            .description("Configuration entry 'Class::field=value'; overrides the configuration file; repeatable")
            .build();
    private final OptionSpec verbose = OptionSpec.builder(VERBOSE_OPTION).arity("0").type(boolean.class).description("Log debug messages").build();

    /**
     * Adds the options to the given command.
     *
     * @param spec the command
     */
    void addTo(CommandSpec spec) {
        spec.addOption(this.name);
        spec.addOption(this.output);
        spec.addOption(this.config);
        spec.addOption(this.overrides);
        spec.addOption(this.verbose);
    }

    /**
     * Returns the project name.
     *
     * @return the project name
     * @throws InvalidInputException if the name is blank or cannot be used in file names
     */
    String projectName() {
        String projectName = this.<String>value(this.name);
        if (projectName == null || projectName.isBlank()) {
            throw new InvalidInputException("The project name must not be blank");
        }
        if (projectName.contains("..") || INVALID_NAME_CHARACTERS.matcher(projectName).find()) {
            throw new InvalidInputException(
                    "The project name '" + projectName + "' cannot be used in file names: it must not contain '..', path separators, " + "control characters, or any of <>:\"|?*");
        }
        return projectName;
    }

    /**
     * Returns the output directory as given by the user.
     *
     * @return the output directory
     */
    Path outputDirectory() {
        Path directory = this.<Path>value(this.output);
        if (directory == null) {
            throw new IllegalStateException("Option " + this.output.longestName() + " has not been parsed");
        }
        return directory;
    }

    /**
     * Checks the output directory without creating it.
     *
     * @return the output directory
     * @throws InvalidInputException if the path exists but is no writable directory
     */
    Path checkOutputDirectory() {
        Path directory = this.outputDirectory();
        if (Files.exists(directory) && (!Files.isDirectory(directory) || !Files.isWritable(directory))) {
            throw new InvalidInputException("Output directory " + directory + " is not a writable directory");
        }
        return directory;
    }

    /**
     * Creates the output directory if it is missing.
     *
     * @return the output directory
     * @throws InvalidInputException if the path exists but is no writable directory, or if the directory cannot be created
     */
    Path createOutputDirectory() {
        Path directory = this.checkOutputDirectory();
        try {
            return Files.createDirectories(directory);
        } catch (IOException e) {
            throw new InvalidInputException("Cannot create output directory " + directory + ": " + e.getMessage(), e);
        }
    }

    /**
     * Returns the configuration file, if given.
     *
     * @return the configuration file or null
     */
    @Nullable
    Path configFile() {
        return this.value(this.config);
    }

    /**
     * Returns the configuration entries given with {@code -C}, in the given order.
     *
     * @return the configuration entries
     */
    List<String> overrides() {
        List<String> entries = this.value(this.overrides);
        return entries == null ? List.of() : List.copyOf(entries);
    }

    /**
     * Returns whether debug logging was requested.
     *
     * @return true if {@value #VERBOSE_OPTION} was given
     */
    boolean verbose() {
        Boolean value = this.value(this.verbose);
        return Boolean.TRUE.equals(value);
    }

    /**
     * Returns the parse result of the command these options were added to.
     *
     * @return the parse result
     * @throws IllegalStateException if the command has not been parsed
     */
    ParseResult parseResult() {
        ParseResult parseResult = this.name.command().commandLine().getParseResult();
        if (parseResult == null) {
            throw new IllegalStateException("The command has not been parsed");
        }
        return parseResult;
    }

    private <T> @Nullable T value(OptionSpec option) {
        return option.getValue();
    }
}
