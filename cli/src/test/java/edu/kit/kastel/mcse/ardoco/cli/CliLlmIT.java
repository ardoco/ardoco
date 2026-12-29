/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;

/**
 * Runs each LLM-based approach command of the CLI in-process on TeaStore and checks that it succeeds and writes results. <b>The runs call a real LLM and may
 * cost money.</b> They only run if {@value #OPT_IN_VARIABLE} is {@code true} and the credentials of the LLM are set. The LLM is
 * {@value #LLM_VARIABLE} (default {@value #DEFAULT_LLM}); the ArTEMiS embeddings use OpenAI unless the LLM is {@code BIFROST_GENERIC} (then Bifrost with
 * {@value #BIFROST_EMBEDDING_MODEL}) or {@value #EMBEDDING_PLATFORM_VARIABLE} and {@value #EMBEDDING_MODEL_VARIABLE} are set; responses are cached as
 * configured by {@code LLM_CACHE_DIR}.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CliLlmIT {
    private static final String OPT_IN_VARIABLE = "ARDOCO_CLI_LLM_IT";
    private static final String LLM_VARIABLE = "ARDOCO_CLI_LLM_IT_LLM";
    private static final String EMBEDDING_PLATFORM_VARIABLE = "ARDOCO_CLI_LLM_IT_EMBEDDING_PLATFORM";
    private static final String EMBEDDING_MODEL_VARIABLE = "ARDOCO_CLI_LLM_IT_EMBEDDING_MODEL";
    private static final String BIFROST_LLM = "BIFROST_GENERIC";
    private static final String BIFROST_EMBEDDING_MODEL = "openai/text-embedding-3-large";
    private static final String DEFAULT_LLM = "GPT_4_1";
    private static final String PROJECT = "teastore";

    private Path directory;
    private String llm;
    /** The embedding settings of ArTEMiS; the embeddings are independent of the LLM and default to OpenAI. */
    private List<String> embeddingSettings = List.of();

    private Path documentation;
    private Path model;
    private Path codeModel;

    @BeforeAll
    void checkOptInAndCredentials(@TempDir Path temporaryDirectory) throws IOException {
        Assumptions.assumeTrue("true".equalsIgnoreCase(Environment.getEnv(OPT_IN_VARIABLE)), OPT_IN_VARIABLE + " is not true; the runs would call an LLM");
        String configuredLlm = Environment.getEnv(LLM_VARIABLE);
        llm = configuredLlm == null || configuredLlm.isBlank() ? DEFAULT_LLM : configuredLlm.trim().toUpperCase(Locale.ROOT);

        embeddingSettings = embeddingSettings();

        directory = temporaryDirectory;
        documentation = copyResource("/teastore.txt", "teastore.txt");
        model = copyResource("/teastore.repository", "teastore.repository");
        codeModel = copyResource("/code/teastore/codeModel.acm", "codeModel.acm");

        // Validation always fails for this call (no model and no code), so no LLM is called; it reports missing credentials of the LLM, too
        StringWriter err = new StringWriter();
        int exitCode = new ArdocoCli(new PrintWriter(new StringWriter()), new PrintWriter(err), ApproachRegistry::load,
                ConfigurationHelper::getDefaultConfigurationOptions, ConfigurationHelper::getConfigurationKeys).run("artemis", "-d", documentation.toString(),
                        "--llm", llm, "--ner-strategy", "class", "-n", PROJECT, "-o", directory.resolve("probe").toString());
        assertThat(exitCode).as(err.toString()).isEqualTo(ArdocoCli.EXIT_USAGE);
        Assumptions.assumeFalse(err.toString().contains("Environment variable"), () -> "Credentials of " + llm + " are missing: " + err);
    }

    @Test
    void exarch() {
        run("exarch", "-d", documentation.toString(), "-c", codeModel.toString(), "--llm", llm);
    }

    @Test
    void artemis() {
        run("artemis", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm", "-c", codeModel.toString(), "--llm", llm,
                "--ner-strategy", "component,class");
    }

    @Test
    void artemisTransarc() {
        run("artemis-transarc", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "pcm", "-c", codeModel.toString(), "--ner-llm", llm);
    }

    @Test
    void artemisExarch() {
        run("artemis-exarch", "-d", documentation.toString(), "-c", codeModel.toString(), "--exarch-llm", llm, "--ner-llm", llm);
    }

    /**
     * Returns the {@code -C} options for the embeddings: the platform and model of {@value #EMBEDDING_PLATFORM_VARIABLE} and
     * {@value #EMBEDDING_MODEL_VARIABLE} if set, Bifrost if the LLM is Bifrost, else none (OpenAI).
     */
    private List<String> embeddingSettings() {
        String platform = Environment.getEnv(EMBEDDING_PLATFORM_VARIABLE);
        String embeddingModel = Environment.getEnv(EMBEDDING_MODEL_VARIABLE);
        if (platform == null || platform.isBlank()) {
            if (!BIFROST_LLM.equals(llm)) {
                return List.of();
            }
            platform = "BIFROST";
            embeddingModel = BIFROST_EMBEDDING_MODEL;
        }
        List<String> settings = new ArrayList<>(List.of("-C", "ArtemisConnectionInformant::embeddingPlatform=" + platform.trim()));
        if (embeddingModel != null && !embeddingModel.isBlank()) {
            settings.addAll(List.of("-C", "ArtemisConnectionInformant::embeddingModelName=" + embeddingModel.trim()));
        }
        return settings;
    }

    private void run(String command, String... arguments) {
        Path output = directory.resolve("out-" + command);
        List<String> args = new ArrayList<>(List.of(command));
        args.addAll(List.of(arguments));
        if (command.startsWith("artemis")) {
            args.addAll(embeddingSettings);
        }
        args.addAll(List.of("-n", PROJECT, "-o", output.toString()));
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        var cli = new ArdocoCli(new PrintWriter(out), new PrintWriter(err), ApproachRegistry::load, ConfigurationHelper::getDefaultConfigurationOptions,
                ConfigurationHelper::getConfigurationKeys);

        long start = System.nanoTime();
        int exitCode = cli.run(args.toArray(String[]::new));
        Duration duration = Duration.ofNanos(System.nanoTime() - start);
        System.out.printf("CliLlmIT: %s with %s finished with exit code %d in %d s%n", command, llm, exitCode, duration.toSeconds());

        assertThat(exitCode).as("exit code of %s; stderr: %s", command, err).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).startsWith("Results written to " + output.toAbsolutePath() + ":");
    }

    private Path copyResource(String resource, String fileName) throws IOException {
        Path target = directory.resolve(fileName);
        try (InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource)) {
            Files.copy(stream, target);
        }
        return target;
    }
}
