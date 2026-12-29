/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;

/**
 * Tests the commands of the LLM-based approaches up to their validation. Every invocation is rejected before a runner is created, so no LLM is called.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LlmApproachCommandTest {
    private final ApproachRegistry registry = ApproachRegistry.load();

    @TempDir
    private Path directory;

    private Path documentation;
    private Path model;
    private Path code;
    private Path output;
    private StringWriter out = new StringWriter();
    private StringWriter err = new StringWriter();

    @BeforeEach
    void createInputs() throws IOException {
        documentation = Files.writeString(directory.resolve("doc.txt"), "The system has a server.", StandardCharsets.UTF_8);
        model = Files.writeString(directory.resolve("model.repository"), "<pcm/>", StandardCharsets.UTF_8);
        code = Files.createDirectory(directory.resolve("code"));
        output = directory.resolve("out");
    }

    @Test
    void registersTheLlmApproaches() {
        assertThat(registry.names()).contains("exarch", "artemis", "artemis-transarc", "artemis-exarch");
    }

    @Test
    void llmIsRequired() {
        assertThat(runApproach("artemis-transarc", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm", "-c", code.toString()))
                .isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--ner-llm");
        assertThat(output).doesNotExist();
    }

    @Test
    void strategyWithoutItsInputExitsWithTwo() {
        assertThat(runApproach("artemis", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm", "--llm", "gpt_4_1", "--ner-strategy",
                "component,class")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("NER strategy CLASS needs code (-c/--code)", "ardoco artemis --help");
        assertThat(output).doesNotExist();
    }

    @Test
    void strategyWithoutAnyModelExitsWithTwo() {
        assertThat(runApproach("artemis", "-d", documentation.toString(), "--llm", "gpt_4_1", "--ner-strategy", "component")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("At least one of -m/--model and -c/--code is required",
                "NER strategy COMPONENT needs an architecture model (-m/--model)");
        assertThat(output).doesNotExist();
    }

    @Test
    void missingCredentialsExitWithTwo() {
        Assumptions.assumeTrue(Environment.getEnv("OPENAI_MODEL_NAME") == null, "OPENAI_MODEL_NAME is set");

        assertThat(runApproach("exarch", "-d", documentation.toString(), "-c", code.toString(), "--llm", "openai_generic")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Environment variable OPENAI_MODEL_NAME is not set; the LLM OPENAI_GENERIC needs it");
        assertThat(output).doesNotExist();
    }

    @Test
    void helpListsTheLlms() {
        assertThat(run("exarch", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString().replaceAll("\\s+", " ")).contains("--llm=<llm>", "GPT_4_1", "BIFROST_GENERIC").doesNotContain("--source", "--code-features");
    }

    private int runApproach(String... args) {
        List<String> arguments = new ArrayList<>(Arrays.asList(args));
        arguments.addAll(List.of("-n", "test", "-o", output.toString()));
        return run(arguments.toArray(String[]::new));
    }

    private int run(String... args) {
        out = new StringWriter();
        err = new StringWriter();
        return new ArdocoCli(new PrintWriter(out), new PrintWriter(err), () -> registry, SortedMaps.immutable::empty, Sets.immutable::empty).run(args);
    }
}
