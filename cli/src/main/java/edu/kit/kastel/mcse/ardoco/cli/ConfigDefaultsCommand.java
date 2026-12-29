/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;

import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;

/**
 * The command {@code ardoco config defaults}: prints the default configuration in the format read by {@code --config}.
 */
final class ConfigDefaultsCommand implements Callable<Integer> {
    /** The name of the command. */
    static final String NAME = "defaults";

    private final PrintWriter out;
    private final Supplier<ImmutableSortedMap<String, String>> defaultConfiguration;
    private final OptionSpec output = OptionSpec.builder("-o", "--output")
            .paramLabel("<file>")
            .type(Path.class)
            .description("File to write the configuration to (default: standard output)")
            .build();

    /**
     * Creates the command.
     *
     * @param out                  the standard output
     * @param defaultConfiguration supplies the default configuration
     */
    ConfigDefaultsCommand(PrintWriter out, Supplier<ImmutableSortedMap<String, String>> defaultConfiguration) {
        this.out = out;
        this.defaultConfiguration = defaultConfiguration;
    }

    /**
     * Creates the specification of this command.
     *
     * @return the command specification
     */
    CommandSpec spec() {
        CommandSpec spec = CommandSpec.wrapWithoutInspection(this).name(NAME);
        spec.usageMessage().description("Prints the default configuration, one entry 'Class::field=value' per line.", "Edit it and pass it to --config.");
        spec.addOption(this.output);
        ArdocoCli.addHelpOption(spec);
        return spec;
    }

    @Override
    public Integer call() {
        ImmutableList<String> lines = ConfigurationLoader.format(this.defaultConfiguration.get());
        @Nullable Path file = this.output.getValue();
        if (file == null) {
            for (String line : lines) {
                this.out.println(line);
            }
            this.out.flush();
        } else {
            try {
                Path parent = file.toAbsolutePath().getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.write(file, lines, StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new InvalidInputException("Cannot write configuration file " + file + ": " + e.getMessage(), e);
            }
        }
        return ArdocoCli.EXIT_SUCCESS;
    }
}
