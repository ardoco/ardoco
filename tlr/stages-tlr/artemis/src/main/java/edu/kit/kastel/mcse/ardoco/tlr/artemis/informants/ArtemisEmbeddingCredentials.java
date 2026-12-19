/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.informants;

import java.util.Arrays;
import java.util.function.UnaryOperator;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingPlatform;
import edu.kit.kastel.mcse.ardoco.llm.util.Bifrost;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCredentials;

/**
 * Checks up front that the environment variables the embedding platform of ArTEMiS needs are set. The platform is independent of the chat LLM and is chosen by
 * the configuration entry {@value #PLATFORM_KEY}.
 */
public final class ArtemisEmbeddingCredentials {
    /** The configuration entry that selects the embedding platform. */
    public static final String PLATFORM_KEY = "ArtemisConnectionInformant::embeddingPlatform";

    private ArtemisEmbeddingCredentials() {
        throw new IllegalAccessError("Utility class");
    }

    /**
     * Returns a problem for each environment variable that the embedding platform in the configuration needs but that is not set or blank.
     *
     * @param configuration the configuration entries of the approach
     * @param environment   the environment, e.g., {@link LlmCredentials#ENVIRONMENT}
     * @return the problems, one per missing variable; empty if all variables are set
     * @throws IllegalArgumentException if the configured embedding platform is unknown
     */
    public static ImmutableList<String> check(ImmutableSortedMap<String, String> configuration, UnaryOperator<String> environment) {
        String configured = configuration.get(PLATFORM_KEY);
        EmbeddingPlatform platform = configured == null ? ArtemisConnectionInformant.DEFAULT_EMBEDDING_PLATFORM : parsePlatform(configured);
        String user = "the ArTEMiS embeddings (platform " + platform + "; configurable with " + PLATFORM_KEY + ")";
        return LlmCredentials.checkVariables(environment, requiredEnvironmentVariables(platform), user);
    }

    /**
     * Parses the platform exactly like the configuration of the informant does: the name has to match an enum constant, including its case.
     */
    private static EmbeddingPlatform parsePlatform(String configured) {
        for (EmbeddingPlatform platform : EmbeddingPlatform.values()) {
            if (String.valueOf(platform).equals(configured)) {
                return platform;
            }
        }
        throw new IllegalArgumentException("Unknown embedding platform '" + configured + "' for " + PLATFORM_KEY + "; valid values: " + Arrays.toString(
                EmbeddingPlatform.values()));
    }

    /**
     * Returns the environment variables that have to be set to use the embedding platform, as read by {@code llm-access}.
     *
     * @param platform the embedding platform
     * @return the names of the required environment variables
     */
    static ImmutableList<String> requiredEnvironmentVariables(EmbeddingPlatform platform) {
        return switch (platform) {
            case OPENAI -> Lists.immutable.of("OPENAI_API_KEY");
            case OLLAMA -> Lists.immutable.of("OLLAMA_EMBEDDING_HOST");
            case BIFROST -> Lists.immutable.of(Bifrost.URL_VARIABLE, Bifrost.API_KEY_VARIABLE);
            case OPENWEBUI -> Lists.immutable.of("OPENWEBUI_URL", "OPENWEBUI_API_KEY");
            case ONNX, MOCK -> Lists.immutable.empty();
        };
    }
}
