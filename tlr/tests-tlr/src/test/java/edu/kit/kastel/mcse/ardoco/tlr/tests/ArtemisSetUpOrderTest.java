/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests;

import java.io.File;
import java.io.IOException;
import java.io.Serial;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Artemis;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;

/**
 * The Artemis runner must apply its persistence configuration before it records the persistence settings for the run-time check in
 * {@code Ardoco.run()}, and the set-up without an output directory must apply it as well. Uses a stub handler and no NER strategy, so neither a
 * Neo4j database nor a language model is involved.
 */
class ArtemisSetUpOrderTest {

    @AfterEach
    void resetPersistence() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("An Artemis runner set up with storage=knowledgegraph after a memory configuration passes the settings check and reaches the first database write")
    void knowledgeGraphSetUpAfterMemoryReachesTheFirstDatabaseWrite(@TempDir File directory) throws IOException {
        PersistenceBridge.setHandler(sentinelHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());

        File inputText = new File(directory, "input.txt");
        Files.writeString(inputText.toPath(), "The client calls the server.");
        File outputDirectory = new File(directory, "out");
        Assertions.assertTrue(outputDirectory.mkdirs());

        MutableSortedMap<String, String> configs = SortedMaps.mutable.empty();
        configs.put("PersistenceBridge::storage", "knowledgegraph");

        Artemis runner = new Artemis("artemis-set-up-order");
        runner.setUp(inputText, null, null, configs.toImmutable(), outputDirectory, LargeLanguageModel.GPT_4_O, List.of());
        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());

        Assertions.assertThrows(SentinelException.class, runner::run);
    }

    @Test
    @DisplayName("An Artemis runner set up without an output directory applies storage=knowledgegraph after a memory configuration")
    void setUpWithoutOutputDirectoryAppliesTheStorage(@TempDir File directory) throws IOException {
        PersistenceBridge.setHandler(sentinelHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());

        File inputText = new File(directory, "input.txt");
        Files.writeString(inputText.toPath(), "The client calls the server.");

        MutableSortedMap<String, String> configs = SortedMaps.mutable.empty();
        configs.put("PersistenceBridge::storage", "knowledgegraph");

        Artemis runner = new Artemis("artemis-set-up-without-output-directory");
        runner.setUp(inputText, null, null, configs.toImmutable(), LargeLanguageModel.GPT_4_O, List.of());

        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
    }

    private static PersistenceHandler sentinelHandler() {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            if ("saveRunMetadataStart".equals(method.getName())) {
                throw new SentinelException();
            }
            if (method.getReturnType() == PersistenceHandler.DatabaseContents.class) {
                return new PersistenceHandler.DatabaseContents(0, false);
            }
            return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
        });
    }

    private static final class SentinelException extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;

        SentinelException() {
            super("first database write reached");
        }
    }
}
