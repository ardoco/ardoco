/* Licensed under MIT 2024-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.informants;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.model.chat.ChatModel;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.llm.cache.Cache;
import edu.kit.kastel.mcse.ardoco.llm.cache.chat.ChatCacheKey;
import edu.kit.kastel.mcse.ardoco.llm.cache.chat.ChatCacheParameter;
import edu.kit.kastel.mcse.ardoco.llm.chat.CachingChatModel;
import edu.kit.kastel.mcse.ardoco.llm.chat.ChatModelPlatform;
import edu.kit.kastel.mcse.ardoco.llm.chat.ChatModelProvider;
import edu.kit.kastel.mcse.ardoco.llm.chat.LlmConfiguration;
import edu.kit.kastel.mcse.ardoco.llm.util.Bifrost;

/**
 * The chat models available to ARDoCo. Model creation, authentication, and response caching are provided by
 * the {@code llm-access} library; this enum only selects the platform, model name, and temperature. Ollama
 * token authentication (via {@code OLLAMA_TOKEN}) and an optional {@code OPENAI_ORGANIZATION_ID} are handled
 * by the library. Bifrost, an OpenAI-compatible gateway, is configured via {@code BIFROST_URL} and {@code BIFROST_API_KEY};
 * its model names carry a provider prefix (for example {@code openai/gpt-4o-mini}). Credentials and hosts are read via
 * {@link Environment}.
 */
@Deterministic
public enum LargeLanguageModel {
    // OPENAI
    GPT_5_5("GPT-5.5", ChatModelPlatform.OPENAI, "gpt-5.5-2026-04-23", 1.0), //
    GPT_4_O("GPT-4o", ChatModelPlatform.OPENAI, "gpt-4o-2024-08-06", 0.0), //
    GPT_4_1("GPT-4.1", ChatModelPlatform.OPENAI, "gpt-4.1-2025-04-14", 0.0), //
    GPT_5_4_NANO("GPT-5.4 nano", ChatModelPlatform.OPENAI, "gpt-5.4-nano-2026-03-17", 0.0), //
    GPT_5_4_MINI("GPT-5.4 mini", ChatModelPlatform.OPENAI, "gpt-5.4-mini-2026-03-17", 0.0), //
    GPT_5_4("GPT-5.4", ChatModelPlatform.OPENAI, "gpt-5.4-2026-03-05", 0.0), //
    GPT_5("GPT-5", ChatModelPlatform.OPENAI, "gpt-5-2025-08-07", 1.0), //
    OPENAI_GENERIC("OPENAI_MODEL_NAME", ChatModelPlatform.OPENAI), //
    // OLLAMA
    OLLAMA_GENERIC("OLLAMA_MODEL_NAME", ChatModelPlatform.OLLAMA), //
    // BIFROST
    BIFROST_GENERIC("BIFROST_MODEL_NAME", ChatModelPlatform.BIFROST);

    private static final Logger logger = LoggerFactory.getLogger(LargeLanguageModel.class);

    private static final int SEED = loadSeed();

    private final @Nullable String humanReadableName;
    private final ChatModelPlatform platform;
    private final @Nullable String modelName;
    private final double temperature;
    /** The environment variable that names the model; empty for models with a fixed name. */
    private final String modelNameVariable;

    LargeLanguageModel(String humanReadableName, ChatModelPlatform platform, String modelName, double temperature) {
        this.humanReadableName = humanReadableName;
        this.platform = platform;
        this.modelName = modelName;
        this.temperature = temperature;
        this.modelNameVariable = "";
    }

    /** Creates a generic model whose name is read from the given environment variable. */
    LargeLanguageModel(String modelNameVariable, ChatModelPlatform platform) {
        this.humanReadableName = Environment.getEnv(modelNameVariable);
        this.platform = platform;
        this.modelName = this.humanReadableName;
        this.temperature = 0.0;
        this.modelNameVariable = modelNameVariable;
    }

    public @Nullable String getHumanReadableName() {
        return humanReadableName;
    }

    public ChatModel create() {
        ChatModelProvider provider = createProvider();
        Cache<ChatCacheKey> cache = LlmCache.cacheManager().getCache(provider.cacheParameters());
        return new CachingChatModel(provider.createChatModel(), cache);
    }

    /**
     * Creates a chat model that bypasses the LLM cache: every request is sent to the LLM.
     *
     * @return The uncached chat model
     */
    public ChatModel createUncached() {
        return createProvider().createChatModel();
    }

    /**
     * Returns the parameters that identify the cache (file) of this model.
     *
     * @return The cache parameters of this model
     */
    ChatCacheParameter cacheParameters() {
        return createProvider().cacheParameters();
    }

    public boolean isGeneric() {
        return !modelNameVariable.isEmpty();
    }

    public boolean isOpenAi() {
        return platform == ChatModelPlatform.OPENAI;
    }

    /**
     * Returns the environment variables that have to be set to use this model: the credentials and the host of its platform, as read by {@code llm-access},
     * and, for {@link #isGeneric() generic} models, the variable that names the model. Optional variables (e.g., {@code OPENAI_ORGANIZATION_ID} or the
     * Ollama authentication) are not included.
     *
     * @return the names of the required environment variables
     */
    public List<String> requiredEnvironmentVariables() {
        List<String> variables = new ArrayList<>(platformVariables());
        if (isGeneric()) {
            variables.add(modelNameVariable);
        }
        return List.copyOf(variables);
    }

    private List<String> platformVariables() {
        return switch (platform) {
            case OPENAI -> List.of("OPENAI_API_KEY");
            case OLLAMA -> List.of("OLLAMA_HOST");
            case BIFROST -> List.of(Bifrost.URL_VARIABLE, Bifrost.API_KEY_VARIABLE);
            case BLABLADOR -> List.of("BLABLADOR_API_KEY");
            case DEEPSEEK -> List.of("DEEPSEEK_API_KEY");
            case OPENWEBUI -> List.of("OPENWEBUI_URL", "OPENWEBUI_API_KEY");
        };
    }

    private ChatModelProvider createProvider() {
        return new ChatModelProvider(LlmConfiguration.builder(platform)
                .modelName(Objects.requireNonNull(modelName, () -> this.name() + " has no model name; set " + modelNameVariable))
                .seed(SEED)
                .temperature(temperature)
                .environment(Environment::getEnv)
                .build());
    }

    private static int loadSeed() {
        String seedEnv = Environment.getEnv("SEED");
        if (seedEnv == null) {
            return 422413373;
        }
        try {
            logger.info("Using SEED: {}", seedEnv);
            return Integer.parseInt(seedEnv);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid SEED environment variable: " + seedEnv, e);
        }
    }
}
