/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.informants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.llm.cache.CacheManager;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingCreator;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingPlatform;
import edu.kit.kastel.mcse.ardoco.llm.util.MapEnvironment;
import edu.kit.kastel.mcse.ardoco.naer.model.NamedEntityType;
import edu.kit.kastel.mcse.ardoco.naer.recognizer.Prompt;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategy;

/**
 * Tests the configurable embedding model of the Artemis connection informants. The live tests need credentials and are skipped without them.
 */
class ArtemisConnectionInformantTest {
    private static final String PLATFORM_KEY = "ArtemisConnectionInformant::embeddingPlatform";
    private static final String MODEL_KEY = "ArtemisConnectionInformant::embeddingModelName";

    @TempDir
    Path cacheDir;

    @Test
    void defaultsToOpenAiEmbeddings() {
        var configuration = createInformant().embeddingConfiguration();

        assertEquals(EmbeddingPlatform.OPENAI, configuration.platform());
        assertEquals("text-embedding-3-large", configuration.modelName());
    }

    @Test
    void embeddingPlatformAndModelAreConfigurable() {
        var informant = createInformant();

        informant.applyConfiguration(SortedMaps.immutable.of(PLATFORM_KEY, "BIFROST", MODEL_KEY, "openai/text-embedding-3-small"));

        var configuration = informant.embeddingConfiguration();
        assertEquals(EmbeddingPlatform.BIFROST, configuration.platform());
        assertEquals("openai/text-embedding-3-small", configuration.modelName());
    }

    @Test
    void bifrostEmbeddingsAreCalculatedAndCached() throws IOException {
        Assumptions.assumeTrue(Environment.getEnv("BIFROST_URL") != null && Environment.getEnv("BIFROST_API_KEY") != null, "Bifrost is not configured");

        embedAndCheck("BIFROST", "openai/text-embedding-3-small", "Embedding_text-embedding-3-small.json");
    }

    @Test
    void ollamaEmbeddingsAreCalculatedAndCached() throws IOException {
        Assumptions.assumeTrue(Environment.getEnv("OLLAMA_EMBEDDING_HOST") != null, "Ollama embeddings are not configured");

        embedAndCheck("OLLAMA", "nomic-embed-text", "Embedding_nomic-embed-text.json");
    }

    private void embedAndCheck(String platform, String modelName, String expectedCacheFile) throws IOException {
        var cacheManager = new CacheManager(cacheDir, new MapEnvironment(Map.of("CACHE_HIERARCHY", "LOCAL")));
        var informant = createInformant();
        informant.applyConfiguration(SortedMaps.immutable.of(PLATFORM_KEY, platform, MODEL_KEY, modelName));

        var creator = EmbeddingCreator.create(informant.embeddingConfiguration(), cacheManager);
        var vector = creator.calculateEmbedding("PaymentService");
        cacheManager.flush();

        assertTrue(vector.length > 0);
        try (var files = Files.list(cacheDir)) {
            assertTrue(files.anyMatch(file -> file.getFileName().toString().equals(expectedCacheFile)), "Missing cache file " + expectedCacheFile);
        }
    }

    private ArtemisConnectionInformant createInformant() {
        return new ClassArtemisConnectionInformant(new DataRepository(), new StubStrategy());
    }

    private static final class StubStrategy implements ArtemisNerStrategy {
        @Override
        public Prompt createPrompt(DataRepository dataRepository) {
            throw new UnsupportedOperationException("Not needed for configuration tests");
        }

        @Override
        public Metamodel getMetamodel() {
            return Metamodel.CODE_WITH_COMPILATION_UNITS;
        }

        @Override
        public NamedEntityType getNamedEntityType() {
            return NamedEntityType.CLASS;
        }
    }
}
