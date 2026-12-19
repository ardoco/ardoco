/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.informants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Test;

class ArtemisEmbeddingCredentialsTest {
    private static final Map<String, String> BIFROST = Map.of("BIFROST_URL", "http://localhost", "BIFROST_API_KEY", "key");

    @Test
    void openAiIsTheDefault() {
        var problems = ArtemisEmbeddingCredentials.check(SortedMaps.immutable.empty(), Map.<String, String>of()::get);

        assertEquals(1, problems.size());
        assertTrue(problems.getOnly().contains("OPENAI_API_KEY"));
        assertTrue(problems.getOnly().contains(ArtemisEmbeddingCredentials.PLATFORM_KEY));
        assertTrue(ArtemisEmbeddingCredentials.check(SortedMaps.immutable.empty(), Map.of("OPENAI_API_KEY", "key")::get).isEmpty());
    }

    @Test
    void bifrostNeedsUrlAndKey() {
        var configuration = SortedMaps.immutable.of(ArtemisEmbeddingCredentials.PLATFORM_KEY, "BIFROST");

        var problems = ArtemisEmbeddingCredentials.check(configuration, Map.<String, String>of()::get);

        assertEquals(2, problems.size());
        assertTrue(problems.anySatisfy(problem -> problem.contains("BIFROST_URL")));
        assertTrue(problems.anySatisfy(problem -> problem.contains("BIFROST_API_KEY")));
        assertTrue(ArtemisEmbeddingCredentials.check(configuration, BIFROST::get).isEmpty());
    }

    @Test
    void platformNamesAreMatchedExactly() {
        for (String name : new String[] { "bifrost", " BIFROST", "BIFROST " }) {
            var configuration = SortedMaps.immutable.of(ArtemisEmbeddingCredentials.PLATFORM_KEY, name);

            var exception = assertThrows(IllegalArgumentException.class, () -> ArtemisEmbeddingCredentials.check(configuration, Map.<String, String>of()::get));
            assertTrue(exception.getMessage().contains(ArtemisEmbeddingCredentials.PLATFORM_KEY));
            assertTrue(exception.getMessage().contains("BIFROST"));
        }
    }

    @Test
    void ollamaNeedsEmbeddingHost() {
        var configuration = SortedMaps.immutable.of(ArtemisEmbeddingCredentials.PLATFORM_KEY, "OLLAMA");

        assertTrue(ArtemisEmbeddingCredentials.check(configuration, Map.<String, String>of()::get).getOnly().contains("OLLAMA_EMBEDDING_HOST"));
    }

    @Test
    void unknownPlatformIsRejected() {
        var configuration = SortedMaps.immutable.of(ArtemisEmbeddingCredentials.PLATFORM_KEY, "nowhere");

        assertThrows(IllegalArgumentException.class, () -> ArtemisEmbeddingCredentials.check(configuration, Map.<String, String>of()::get));
    }
}
