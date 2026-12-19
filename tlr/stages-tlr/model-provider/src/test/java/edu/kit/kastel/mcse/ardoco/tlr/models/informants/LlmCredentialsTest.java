/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.informants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LlmCredentialsTest {

    @Test
    void reportsNothingIfAllVariablesAreSet() {
        Map<String, String> environment = Map.of("OPENAI_API_KEY", "key", "OLLAMA_HOST", "http://localhost:11434", "OLLAMA_MODEL_NAME", "llama");

        assertThat(LlmCredentials.check(environment::get, LargeLanguageModel.GPT_4_1, LargeLanguageModel.OLLAMA_GENERIC)).isEmpty();
    }

    @Test
    void reportsEachMissingVariableOnceWithTheLlmsThatNeedIt() {
        Map<String, String> environment = Map.of("OPENAI_API_KEY", " ");

        assertThat(LlmCredentials.check(environment::get, LargeLanguageModel.GPT_4_1, LargeLanguageModel.GPT_5, LargeLanguageModel.GPT_4_1)).singleElement()
                .asString()
                .startsWith("Environment variable OPENAI_API_KEY is not set; the LLMs GPT_4_1, GPT_5 need it");
    }

    @Test
    void reportsPlatformAndModelNameVariablesOfGenericModels() {
        Map<String, String> environment = Map.of("BIFROST_URL", "http://localhost:8080");

        assertThat(LlmCredentials.check(environment::get, LargeLanguageModel.BIFROST_GENERIC)).hasSize(2)
                .anySatisfy(problem -> assertThat(problem).contains("BIFROST_API_KEY"))
                .anySatisfy(problem -> assertThat(problem).contains("BIFROST_MODEL_NAME"));
    }
}
