/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConfigDefaultsCommandTest {
    private final ConfigurationLoader loader = new ConfigurationLoader(ConfigurationHelper::getConfigurationKeys);

    private ImmutableSortedMap<String, String> defaults;
    private StringWriter out = new StringWriter();
    private StringWriter err = new StringWriter();

    @TempDir
    private Path directory;

    @BeforeAll
    void computeDefaults() {
        defaults = ConfigurationHelper.getDefaultConfigurationOptions();
        assertThat(defaults).isNotEmpty();
    }

    @Test
    void printsDefaultsThatParseBackUnchanged() {
        assertThat(run("config", "defaults")).isEqualTo(ArdocoCli.EXIT_SUCCESS);

        var lines = out.toString().lines().toList();
        assertThat(lines).hasSize(defaults.size());
        assertThat(loader.parse(lines, "stdout")).isEqualTo(defaults);
        assertThat(loader.unknownKeys(loader.parse(lines, "stdout"))).isEmpty();
    }

    @Test
    void writesDefaultsToFileThatParsesBackUnchanged() {
        Path file = directory.resolve("sub").resolve("defaults.txt");

        assertThat(run("config", "defaults", "-o", file.toString())).isEqualTo(ArdocoCli.EXIT_SUCCESS);

        assertThat(out.toString()).isEmpty();
        assertThat(loader.read(file)).isEqualTo(defaults);
        assertThat(loader.load(file, List.of())).isEqualTo(defaults);
    }

    @Test
    void configWithoutSubcommandExitsWithTwo() {
        assertThat(run("config")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Missing required command", "ardoco config --help");
    }

    @Test
    void helpListsDefaultsCommand() {
        assertThat(run("config", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("defaults").doesNotContain("--version");
    }

    @Test
    void defaultsHelpShowsOutputOption() {
        assertThat(run("config", "defaults", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("--output", "--help").doesNotContain("--version");
    }

    private int run(String... args) {
        out = new StringWriter();
        err = new StringWriter();
        return new ArdocoCli(new PrintWriter(out), new PrintWriter(err), () -> ApproachRegistry.of(List.of()), () -> defaults, Sets.immutable::empty).run(args);
    }
}
