/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;

/**
 * Runs each approach command of the CLI in-process on TeaStore (inputs from the pipeline-core test resources) and checks that it succeeds and writes
 * results. The quality of the results is covered by the evaluation tests of the approaches.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CliIT {
    private static final String PROJECT = "teastore";

    private Path directory;

    private Path documentation;
    private Path model;
    private Path codeModel;

    @BeforeAll
    void copyInputs(@TempDir Path temporaryDirectory) throws IOException {
        directory = temporaryDirectory;
        documentation = copyResource("/teastore.txt", "teastore.txt");
        model = copyResource("/teastore.repository", "teastore.repository");
        codeModel = copyResource("/code/teastore/codeModel.acm", "codeModel.acm");
    }

    @Test
    void swattr() throws IOException {
        Path output = run("swattr", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm");
        assertResultWithEntries(output, "sadSamTlr_" + PROJECT + ".csv");
    }

    @Test
    void arcotl() throws IOException {
        Path output = run("arcotl", "-m", model.toString(), "--model-format", "pcm", "-c", codeModel.toString());
        assertResultWithEntries(output, "samCodeTlr_" + PROJECT + ".csv");
    }

    @Test
    void transarc() throws IOException {
        Path output = run("transarc", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm", "-c", codeModel.toString());
        assertResultWithEntries(output, "sadCodeTlr_" + PROJECT + ".csv");
    }

    @Test
    void ardocode() throws IOException {
        Path output = run("ardocode", "-d", documentation.toString(), "-c", codeModel.toString());
        assertResultWithEntries(output, "sadCodeTlr_" + PROJECT + ".csv");
    }

    @Test
    void inconsistency() {
        Path output = run("inconsistency", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm");
        assertThat(output.resolve("inconsistencyDetection_" + PROJECT + ".txt")).isNotEmptyFile();
    }

    private Path run(String command, String... inputs) {
        Path output = directory.resolve("out-" + command);
        List<String> args = new ArrayList<>(List.of(command));
        args.addAll(List.of(inputs));
        args.addAll(List.of("-n", PROJECT, "-o", output.toString()));
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        var cli = new ArdocoCli(new PrintWriter(out), new PrintWriter(err), ApproachRegistry::load, ConfigurationHelper::getDefaultConfigurationOptions,
                ConfigurationHelper::getConfigurationKeys);

        long start = System.nanoTime();
        int exitCode = cli.run(args.toArray(String[]::new));
        Duration duration = Duration.ofNanos(System.nanoTime() - start);
        System.out.printf("CliIT: %s finished with exit code %d in %d s%n", command, exitCode, duration.toSeconds());

        assertThat(exitCode).as("exit code of %s; stderr: %s", command, err).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).startsWith("Results written to " + output.toAbsolutePath() + ":");
        return output;
    }

    private void assertResultWithEntries(Path output, String fileName) throws IOException {
        Path file = output.resolve(fileName);
        assertThat(file).isNotEmptyFile();
        assertThat(Files.readAllLines(file, StandardCharsets.UTF_8)).as("header and at least one trace link in %s", fileName).hasSizeGreaterThan(1);
        assertThat(output.resolve("traceLinks_" + PROJECT + ".txt")).isNotEmptyFile();
    }

    private Path copyResource(String resource, String fileName) throws IOException {
        Path target = directory.resolve(fileName);
        try (InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource)) {
            Files.copy(stream, target);
        }
        return target;
    }
}
