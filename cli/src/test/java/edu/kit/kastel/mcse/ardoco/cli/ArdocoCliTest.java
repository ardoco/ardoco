/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ArdocoCliTest {
    private StringWriter out = new StringWriter();
    private StringWriter err = new StringWriter();

    @Test
    void helpExitsWithZero() {
        assertThat(run("--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("Usage: ardoco", "--version");
        assertThat(err.toString()).isEmpty();
    }

    @Test
    void versionExitsWithZero() {
        assertThat(run("--version")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).startsWith("ARDoCo CLI ").doesNotContain("unknown", "${");
    }

    @Test
    void unknownCommandExitsWithTwo() {
        assertThat(run("no-such-command")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("no-such-command");
    }

    @Test
    void unknownOptionExitsWithTwo() {
        assertThat(run("--no-such-option")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--no-such-option");
    }

    @Test
    void verboseSetsDebugLogLevel() {
        String previous = System.getProperty(ArdocoCli.LOG_LEVEL_PROPERTY);
        try {
            System.clearProperty(ArdocoCli.LOG_LEVEL_PROPERTY);
            ArdocoCli.configureLogging(new String[] { "transarc", "--", "--verbose" });
            assertThat(System.getProperty(ArdocoCli.LOG_LEVEL_PROPERTY)).isNull();

            ArdocoCli.configureLogging(new String[] { "transarc", "--verbose" });
            assertThat(System.getProperty(ArdocoCli.LOG_LEVEL_PROPERTY)).isEqualTo("debug");
        } finally {
            if (previous == null) {
                System.clearProperty(ArdocoCli.LOG_LEVEL_PROPERTY);
            } else {
                System.setProperty(ArdocoCli.LOG_LEVEL_PROPERTY, previous);
            }
        }
    }

    private int run(String... args) {
        out = new StringWriter();
        err = new StringWriter();
        return new ArdocoCli(new PrintWriter(out), new PrintWriter(err), () -> SortedMaps.immutable.empty()).run(args);
    }
}
