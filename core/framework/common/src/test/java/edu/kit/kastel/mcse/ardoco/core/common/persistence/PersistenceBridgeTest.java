/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import java.util.Collection;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import edu.kit.kastel.mcse.ardoco.core.api.entity.Entity;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Model;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.naer.model.NamedEntityType;

class PersistenceBridgeTest {

    @AfterEach
    void resetStorage() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("storage=knowledgegraph enables writes and exposes the registered handler")
    void storageKnowledgeGraphEnablesWrites() {
        ThrowingPersistenceHandler throwingHandler = new ThrowingPersistenceHandler();
        PersistenceBridge.setHandler(throwingHandler);

        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));

        Assertions.assertEquals("knowledgegraph", String.valueOf(PersistenceBridge.getStorage()));
        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
        Assertions.assertSame(throwingHandler, PersistenceBridge.requireHandler());
    }

    @Test
    @DisplayName("the old storage value neo4j is rejected with a message naming knowledgegraph")
    void oldStorageValueNeo4jIsRejected() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "neo4j");
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class, () -> bridge.applyConfiguration(config));

        Assertions.assertTrue(exception.getMessage().contains("knowledgegraph"), exception.getMessage());
        Assertions.assertEquals("memory", String.valueOf(PersistenceBridge.getStorage()));
    }

    @Test
    @DisplayName("the old wipe opt-in key is rejected with a message naming PersistenceBridge::knowledgeGraphAllowWipe")
    void oldAllowWipeKeyIsRejected() {
        var config = SortedMaps.immutable.with("PersistenceBridge::neo4jAllowWipe", "true");
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class, () -> bridge.applyConfiguration(config));

        Assertions.assertTrue(exception.getMessage().contains("PersistenceBridge::neo4jAllowWipe"), exception.getMessage());
        Assertions.assertTrue(exception.getMessage().contains("PersistenceBridge::knowledgeGraphAllowWipe"), exception.getMessage());
    }

    @Test
    @DisplayName("storage resets to memory when applyConfiguration omits the key, instead of keeping the previous run's value")
    void storageResetsToMemoryWhenAbsent() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));
        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());

        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());

        Assertions.assertEquals(PersistenceStorage.MEMORY, PersistenceBridge.getStorage());
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
        Assertions.assertThrows(IllegalStateException.class, PersistenceBridge::requireHandler);
    }

    @Test
    @DisplayName("storage=memory reads no Neo4j environment variable and gives the same state with and without NEO4J_URI set")
    void memoryStorageReadsNoEnvironmentVariable() {
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "memory"));
            PersistenceStorage withoutUri = PersistenceBridge.getStorage();

            environment.when(() -> Environment.getEnv("NEO4J_URI")).thenReturn("bolt://example.invalid:7687");
            PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "memory"));

            Assertions.assertEquals(PersistenceStorage.MEMORY, withoutUri);
            Assertions.assertEquals(withoutUri, PersistenceBridge.getStorage());
            Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
            Assertions.assertThrows(IllegalStateException.class, PersistenceBridge::requireHandler);
            environment.verify(() -> Environment.getEnv(ArgumentMatchers.anyString()), Mockito.never());
        }
    }

    @Test
    @DisplayName("storage=knowledgegraph still resolves the connection from the environment when the configuration does not set it")
    void knowledgeGraphStorageResolvesConnectionFromEnvironment() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));

            Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
            environment.verify(() -> Environment.getEnv("NEO4J_URI"));
            environment.verify(() -> Environment.getEnv("NEO4J_USERNAME"));
            environment.verify(() -> Environment.getEnv("NEO4J_PASSWORD"));
        }
    }

    @Test
    @DisplayName("storage=knowledgegraph without a password is no set-up error: the bootstrap goes on to the provider lookup")
    void knowledgeGraphStorageWithoutPasswordBootstrapsWithoutAuthentication() {
        PersistenceBridge.clearHandler();
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "PersistenceBridge::neo4jUri", "bolt://example.invalid:7687",
                "PersistenceBridge::neo4jUsername", "example-user");
        PersistenceBridge bridge = PersistenceBridge.getInstance();
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(config));

            Assertions.assertTrue(exception.getMessage().contains("PersistenceHandlerProvider"), exception.getMessage());
            Assertions.assertTrue(exception.getMessage().contains("ServiceLoader"), exception.getMessage());
            Assertions.assertFalse(exception.getMessage().contains("NEO4J_PASSWORD"), exception.getMessage());
            Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
            environment.verify(() -> Environment.getEnv("NEO4J_PASSWORD"));
        }
    }

    @Test
    @DisplayName("storage=knowledgegraph with a blank password is treated like no password")
    void knowledgeGraphStorageWithBlankPasswordBootstrapsWithoutAuthentication() {
        PersistenceBridge.clearHandler();
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "PersistenceBridge::neo4jPassword", "  ");
        PersistenceBridge bridge = PersistenceBridge.getInstance();
        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(config));

            Assertions.assertTrue(exception.getMessage().contains("PersistenceHandlerProvider"), exception.getMessage());
            Assertions.assertTrue(exception.getMessage().contains("ServiceLoader"), exception.getMessage());
            Assertions.assertFalse(exception.getMessage().contains("NEO4J_PASSWORD"), exception.getMessage());
            Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
        }
    }

    @Test
    @DisplayName("A blank uri, username or wipe opt-in counts as not set, so the environment or the default applies")
    void blankConnectionSettingsCountAsNotSet() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        var blankConfig = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "PersistenceBridge::neo4jUri", "  ",
                "PersistenceBridge::neo4jUsername", "", "PersistenceBridge::knowledgeGraphAllowWipe", " ");
        var explicitConfig = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "PersistenceBridge::neo4jUri", "bolt://127.0.0.1:7687",
                "PersistenceBridge::neo4jUsername", "neo4j");
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            environment.when(() -> Environment.getEnv("ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE")).thenReturn("true");
            PersistenceBridge.getInstance().applyConfiguration(explicitConfig);
            var explicit = Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings());

            PersistenceBridge.getInstance().applyConfiguration(blankConfig);
            var blank = Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings());

            Assertions.assertAll(() -> Assertions.assertEquals("bolt://127.0.0.1:7687", blank.uri()), () -> Assertions.assertEquals(explicit.connection(), blank
                    .connection()), () -> Assertions.assertTrue(blank.allowWipe()));
        }
    }

    @Test
    @DisplayName("The wipe opt-in is read from ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE when the configuration does not set it, not from NEO4J_ALLOW_WIPE, and is off by default")
    void allowWipeIsReadFromTheEnvironment() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph");
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            PersistenceBridge.getInstance().applyConfiguration(config);
            Assertions.assertFalse(Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings())
                    .allowWipe());

            environment.when(() -> Environment.getEnv("NEO4J_ALLOW_WIPE")).thenReturn("true");
            PersistenceBridge.getInstance().applyConfiguration(config);
            Assertions.assertFalse(Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings())
                    .allowWipe());

            environment.when(() -> Environment.getEnv("ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE")).thenReturn("true");
            PersistenceBridge.getInstance().applyConfiguration(config);
            Assertions.assertTrue(Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings())
                    .allowWipe());
        }
    }

    @Test
    @DisplayName("storage=memory never calls the handler")
    void storageMemoryWritesNothing() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "memory"));

        Assertions.assertDoesNotThrow(() -> PersistenceBridge.saveNounMapping(null));
        Assertions.assertDoesNotThrow(() -> PersistenceBridge.deleteNounMapping("id"));
        Assertions.assertDoesNotThrow(() -> PersistenceBridge.saveRecommendedInstance(null, Metamodel.ARCHITECTURE_WITH_COMPONENTS));
        Assertions.assertDoesNotThrow(() -> PersistenceBridge.saveNamedArchitectureEntity(null, new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS,
                NamedEntityType.COMPONENT), false));
        Assertions.assertDoesNotThrow(() -> PersistenceBridge.saveTraceLinks(List.of(new FakeTraceLink())));
    }

    @Test
    @DisplayName("in storage=knowledgegraph a failing write propagates instead of being swallowed")
    void writeFailurePropagatesInKnowledgeGraphStorage() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));

        RuntimeException exception = Assertions.assertThrows(RuntimeException.class, () -> PersistenceBridge.saveNounMapping(null));
        Assertions.assertEquals("simulated Neo4j down", exception.getMessage());
    }

    @Test
    @DisplayName("in storage=knowledgegraph a missing handler is an error, never a silently skipped write")
    void missingHandlerInKnowledgeGraphStorageIsAnError() {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));
        PersistenceBridge.clearHandler();

        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> PersistenceBridge.saveNounMapping(null));
        Assertions.assertTrue(exception.getMessage().contains("PersistenceBridge::storage=knowledgegraph"));
    }

    @Test
    @DisplayName("storage=knowledgegraph without a registered PersistenceHandlerProvider aborts with a clear message")
    void storageKnowledgeGraphWithoutProviderAborts() {
        PersistenceBridge.clearHandler();

        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "PersistenceBridge::neo4jPassword", "test-password");
        PersistenceBridge bridge = PersistenceBridge.getInstance();
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(config));
        Assertions.assertTrue(exception.getMessage().contains("PersistenceHandlerProvider"));
        Assertions.assertTrue(exception.getMessage().contains("ServiceLoader"));
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
    }

    @Test
    @DisplayName("an invalid storage value is rejected with a clear error instead of silently defaulting")
    void invalidStorageValueIsRejected() {
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "KNOWLEDGEGRAPH");
        PersistenceBridge bridge = PersistenceBridge.getInstance();
        Assertions.assertThrows(IllegalArgumentException.class, () -> bridge.applyConfiguration(config));
    }

    static List<String> legacyKeys() {
        return PersistenceBridge.LEGACY_KEYS;
    }

    @ParameterizedTest
    @MethodSource("legacyKeys")
    @DisplayName("a removed per-kind persistence flag is rejected with a message naming the key and the storage setting")
    void legacyKeysAreRejected(String legacyKey) {
        PersistenceBridge.setHandler(new ThrowingPersistenceHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));

        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", legacyKey, "true");
        PersistenceBridge bridge = PersistenceBridge.getInstance();
        IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class, () -> bridge.applyConfiguration(config));
        Assertions.assertTrue(exception.getMessage().contains(legacyKey));
        Assertions.assertTrue(exception.getMessage().contains("PersistenceBridge::storage=memory|knowledgegraph"));
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage(), "a rejected configuration must not leave the previous knowledge-graph mode active");
    }

    private static final class FakeTraceLink extends TraceLink<Entity, Entity> {
        private FakeTraceLink() {
            super(null, null);
        }
    }

    private static final class ThrowingPersistenceHandler implements PersistenceHandler {
        private RuntimeException fail() {
            return new RuntimeException("simulated Neo4j down");
        }

        @Override
        public void saveModel(Metamodel metamodel, Model model) {
            throw fail();
        }

        @Override
        public void savePreprocessedText(Text text, String identifier) {
            throw fail();
        }

        @Override
        public boolean saveTraceLinks(Collection<? extends TraceLink<?, ?>> traceLinks) {
            throw fail();
        }

        @Override
        public boolean addInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
            throw fail();
        }

        @Override
        public void deleteModel(Metamodel metamodel) {
            throw fail();
        }

        @Override
        public void deletePreprocessedText(String identifier) {
            throw fail();
        }

        @Override
        public void deleteInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
            throw fail();
        }

        @Override
        public void deleteAllInconsistencies() {
            throw fail();
        }

        @Override
        public DatabaseContents inspectDatabase() {
            throw fail();
        }

        @Override
        public void deleteAllData() {
            throw fail();
        }

        @Override
        public void saveNounMapping(NounMapping nounMapping) {
            throw fail();
        }

        @Override
        public void saveNounMappings(Collection<NounMapping> nounMappings) {
            throw fail();
        }

        @Override
        public void deleteNounMapping(String ardocoId) {
            throw fail();
        }

        @Override
        public void saveRecommendedInstance(RecommendedInstance recommendedInstance, Metamodel metamodel) {
            throw fail();
        }

        @Override
        public void saveRecommendedInstances(Collection<RecommendedInstance> recommendedInstances, Metamodel metamodel) {
            throw fail();
        }

        @Override
        public void saveSimpleText(edu.kit.kastel.mcse.ardoco.core.api.text.SimpleText simpleText, String identifier) {
            throw fail();
        }

        @Override
        public void saveProjectMetadata(String projectName, String inputText) {
            throw fail();
        }

        @Override
        public void saveNamedArchitectureEntity(edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity entity,
                ArtemisTarget target, boolean unlinked) {
            throw fail();
        }

        @Override
        public void saveNamedArchitectureEntities(
                Collection<edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity> entities, ArtemisTarget target,
                boolean unlinked) {
            throw fail();
        }

        @Override
        public void saveRunMetadataStart(String projectName, String startTimestamp, String configurationJson) {
            throw fail();
        }

        @Override
        public void saveRunMetadataFinish(String projectName, String finishTimestamp) {
            throw fail();
        }

        @Override
        public String exportGraphAsJson() {
            throw fail();
        }
    }
}
