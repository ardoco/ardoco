/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.io.File;
import java.io.Serial;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.pipeline.AbstractPipelineStep;

/**
 * A knowledge-graph run starts only on an empty database, and it exports to the directory of the current call: a failed {@code runAndSave} does
 * not leave its output directory behind for a later bare {@code run()}, and a blank export path counts as not set.
 */
class ArdocoKnowledgeGraphStartTest {

    private static final String STORAGE_KEY = "PersistenceBridge::storage";
    private static final String EXPORT_PATH_KEY = "PersistenceBridge::knowledgeGraphExportPath";
    private static final String EXPORT_PATH_VARIABLE = "ARDOCO_KNOWLEDGE_GRAPH_EXPORT_PATH";
    private static final String PROJECT = "knowledge-graph-start";
    private static final String EXPORT_FILE = "knowledgeGraph_" + PROJECT + ".json";

    private final List<String> handlerCalls = new ArrayList<>();

    @AfterEach
    void resetStorage() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("Data of an earlier ArDoCo run (with a RunMetadata node) makes a knowledge-graph run fail before any write, with a message that names the opt-in")
    void dataOfAnEarlierRunIsRefusedBeforeAnyWrite() {
        PersistenceBridge.setHandler(RecordingPersistenceHandler.create(this.handlerCalls, new PersistenceHandler.DatabaseContents(2, true)));
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph"));
        Ardoco ardoco = new Ardoco(PROJECT);

        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, ardoco::run);

        Assertions.assertEquals(List.of("inspectDatabase"), this.handlerCalls, "nothing may be written or deleted before the run stops");
        String message = thrown.getMessage();
        Assertions.assertTrue(message.contains("node count 2"), message);
        Assertions.assertTrue(message.contains("looks like data of an earlier ArDoCo run"), message);
        Assertions.assertTrue(message.contains("PersistenceBridge::knowledgeGraphAllowWipe=true"), message);
        Assertions.assertTrue(message.contains("ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE=true"), message);
    }

    @Test
    @DisplayName("The refusal says that a run deletes all data in its database when it ends, and does not claim a deletion at the start of every run")
    void refusalNamesTheDeletionAtTheEndOfARun() {
        PersistenceBridge.setHandler(RecordingPersistenceHandler.create(this.handlerCalls, new PersistenceHandler.DatabaseContents(2, true)));
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph"));
        Ardoco ardoco = new Ardoco(PROJECT);

        String message = Assertions.assertThrows(IllegalStateException.class, ardoco::run).getMessage();

        Assertions.assertTrue(message.contains("deletes all data in its database when it ends, so runs must not share a database"), message);
        Assertions.assertFalse(message.contains("at the start"), message);
    }

    @Test
    @DisplayName("Data that no ArDoCo run wrote makes a knowledge-graph run fail before any write, with a message that says so")
    void foreignDataIsRefusedBeforeAnyWrite() {
        PersistenceBridge.setHandler(RecordingPersistenceHandler.create(this.handlerCalls, new PersistenceHandler.DatabaseContents(3, false)));
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph"));
        Ardoco ardoco = new Ardoco(PROJECT);

        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, ardoco::run);

        Assertions.assertEquals(List.of("inspectDatabase"), this.handlerCalls, "nothing may be written or deleted before the run stops");
        Assertions.assertTrue(thrown.getMessage().contains("no ArDoCo run wrote the data"), thrown.getMessage());
    }

    @Test
    @DisplayName("With the opt-in, data of an earlier ArDoCo run is deleted before the run writes")
    void dataOfAnEarlierRunIsDeletedWithTheOptIn(@TempDir File exportDirectory) {
        PersistenceBridge.setHandler(RecordingPersistenceHandler.create(this.handlerCalls, new PersistenceHandler.DatabaseContents(2, true)));
        PersistenceBridge.getInstance()
                .applyConfiguration(SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph", "PersistenceBridge::knowledgeGraphAllowWipe", "true",
                        EXPORT_PATH_KEY, exportDirectory.getAbsolutePath()));
        Ardoco ardoco = withNoOpStep(new Ardoco(PROJECT));

        ardoco.run();

        Assertions.assertEquals(List.of("inspectDatabase", "deleteAllData", "saveRunMetadataStart"), this.handlerCalls.subList(0, 3));
    }

    @Test
    @DisplayName("A knowledge-graph run on an empty database does not delete anything before it writes")
    void emptyDatabaseIsNotWipedBeforeTheRun(@TempDir File exportDirectory) {
        PersistenceBridge.setHandler(RecordingPersistenceHandler.create(this.handlerCalls, new PersistenceHandler.DatabaseContents(0, false)));
        PersistenceBridge.getInstance()
                .applyConfiguration(SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph", EXPORT_PATH_KEY, exportDirectory.getAbsolutePath()));
        Ardoco ardoco = withNoOpStep(new Ardoco(PROJECT));

        ardoco.run();

        Assertions.assertEquals(List.of("inspectDatabase", "saveRunMetadataStart"), this.handlerCalls.subList(0, 2));
        Assertions.assertTrue(new File(exportDirectory, EXPORT_FILE).isFile());
    }

    @Test
    @DisplayName("After a failed runAndSave, a bare run of the same instance exports to the configured path, not to the earlier output directory")
    void failedRunAndSaveDoesNotLeaveItsOutputDirectoryBehind(@TempDir File directory) {
        File outputDirectory = new File(directory, "output");
        File configuredDirectory = new File(directory, "configured");
        PersistenceBridge.setHandler(failingOnFirstRunMetadataStart(RecordingPersistenceHandler.create(this.handlerCalls,
                new PersistenceHandler.DatabaseContents(0, false))));
        PersistenceBridge.getInstance()
                .applyConfiguration(SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph", EXPORT_PATH_KEY, configuredDirectory.getAbsolutePath()));
        Ardoco ardoco = withNoOpStep(new Ardoco(PROJECT));

        Assertions.assertThrows(InjectedFailure.class, () -> ardoco.runAndSave(outputDirectory));
        ardoco.run();

        Assertions.assertTrue(new File(configuredDirectory, EXPORT_FILE).isFile(), "the bare run must export to the configured path");
        Assertions.assertFalse(new File(outputDirectory, EXPORT_FILE).exists(), "the bare run must not export to the output directory of the failed call");
    }

    @Test
    @DisplayName("A blank export path in the configuration counts as not set, so the environment variable is used")
    void blankConfiguredExportPathFallsBackToTheEnvironment(@TempDir File exportDirectory) {
        PersistenceBridge.setHandler(RecordingPersistenceHandler.create(this.handlerCalls, new PersistenceHandler.DatabaseContents(0, false)));
        ImmutableSortedMap<String, String> configuration = SortedMaps.immutable.with(STORAGE_KEY, "knowledgegraph", EXPORT_PATH_KEY, "  ");
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            environment.when(() -> Environment.getEnv(EXPORT_PATH_VARIABLE)).thenReturn(exportDirectory.getAbsolutePath());
            PersistenceBridge.getInstance().applyConfiguration(configuration);
            Ardoco ardoco = withNoOpStep(new Ardoco(PROJECT));

            ardoco.run();
        }

        Assertions.assertTrue(new File(exportDirectory, EXPORT_FILE).isFile(), "the export must use the environment variable");
    }

    private static Ardoco withNoOpStep(Ardoco ardoco) {
        ardoco.addPipelineStep(new AbstractPipelineStep("NoOpStep", ardoco.getDataRepository()) {
            @Override
            protected void process() {
                // the step only makes the pipeline non-empty
            }

            @Override
            protected void before() {
                // nothing to prepare
            }

            @Override
            protected void after() {
                // nothing to finish
            }

            @Override
            protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
                // no internal objects
            }
        });
        return ardoco;
    }

    private static PersistenceHandler failingOnFirstRunMetadataStart(PersistenceHandler delegate) {
        boolean[] failed = { false };
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            Object result = method.invoke(delegate, args);
            if ("saveRunMetadataStart".equals(method.getName()) && !failed[0]) {
                failed[0] = true;
                throw new InjectedFailure();
            }
            return result;
        });
    }

    private static final class InjectedFailure extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;

        InjectedFailure() {
            super("injected failure in saveRunMetadataStart");
        }
    }
}
