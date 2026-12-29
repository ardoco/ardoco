/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.function.Supplier;

import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;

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

    @Test
    void failingInitializationOfApproachesExitsWithTwo() {
        Supplier<ApproachRegistry> registry = () -> {
            throw new ExceptionInInitializerError(new IllegalArgumentException("Invalid SEED environment variable: x"));
        };

        assertThat(run(registry, "--help")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(out.toString()).isEmpty();
        assertThat(err.toString()).contains("Error: cannot initialize the approaches: Invalid SEED environment variable: x", "--verbose")
                .doesNotContain("\tat ");
    }

    @Test
    void failingInitializationShowsStackTraceIfVerbose() {
        Supplier<ApproachRegistry> registry = () -> {
            throw new ExceptionInInitializerError(new IllegalArgumentException("Invalid SEED environment variable: x"));
        };

        assertThat(run(registry, "--verbose", "--help")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Invalid SEED environment variable: x", "\tat ");
    }

    @Test
    void reportsCauseOfClassThatFailedToInitializeBefore() {
        Supplier<ApproachRegistry> registry = () -> {
            var error = new NoClassDefFoundError("Could not initialize class LargeLanguageModel");
            error.initCause(new ExceptionInInitializerError(new IllegalStateException("Malformed entry in .env")));
            throw error;
        };

        assertThat(run(registry, "--help")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Error: cannot initialize the approaches: Malformed entry in .env");
    }

    @Test
    void rethrowsOtherLinkageErrors() {
        Supplier<ApproachRegistry> registry = () -> {
            throw new NoClassDefFoundError("Missing");
        };

        assertThatThrownBy(() -> run(registry, "--help")).isInstanceOf(NoClassDefFoundError.class);
    }

    private int run(String... args) {
        return run(() -> ApproachRegistry.of(List.of()), args);
    }

    private int run(Supplier<ApproachRegistry> registry, String... args) {
        out = new StringWriter();
        err = new StringWriter();
        return new ArdocoCli(new PrintWriter(out), new PrintWriter(err), registry, () -> SortedMaps.immutable.empty(), Sets.immutable::empty).run(args);
    }
}
