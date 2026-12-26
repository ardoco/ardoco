/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.informants;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;

/**
 * Calls a real Bifrost gateway. Skipped unless {@code BIFROST_URL}, {@code BIFROST_API_KEY} and {@code BIFROST_MODEL_NAME} are set, so it only runs locally.
 */
class BifrostChatModelLiveTest {
    @TempDir
    Path cacheDir;

    @BeforeEach
    void configure() {
        LlmCache.configure(cacheDir.toString());
    }

    @AfterEach
    void reset() {
        LlmCache.reset();
    }

    @Test
    void bifrostAnswersChatRequest() {
        Assumptions.assumeTrue(Environment.getEnv("BIFROST_URL") != null && Environment.getEnv("BIFROST_API_KEY") != null && Environment.getEnv(
                "BIFROST_MODEL_NAME") != null, "Bifrost is not configured");

        var answer = LargeLanguageModel.BIFROST_GENERIC.createUncached().chat("Reply with the single word: pong");

        assertFalse(answer.isBlank());
    }
}
