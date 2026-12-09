/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.pipeline.AbstractPipelineStep;

/**
 * A knowledge-graph run whose storage mode is switched to memory while the run is in progress (for example by another runner set up in
 * between) has no persistence handler left for its export and its wipe. The run must then fail with a clear {@link IllegalStateException} instead of a
 * {@link NullPointerException}.
 */
class ArdocoStorageChangeDuringRunTest {

    private static final String EXPECTED_MESSAGE = "PersistenceBridge::storage is memory, not knowledgegraph, so no PersistenceHandler is available; the persistence settings were changed while a knowledge-graph run was in progress";

    private final List<String> handlerCalls = new ArrayList<>();

    @AfterEach
    void resetStorage() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("Storage switched to memory during a successful knowledge-graph run: the export fails with an IllegalStateException")
    void exportAfterStorageChangeFailsWithIllegalStateException() {
        Ardoco ardoco = knowledgeGraphRunWithStorageChangingStep(null);

        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, ardoco::run);

        Assertions.assertEquals(EXPECTED_MESSAGE, thrown.getMessage());
        Assertions.assertFalse(this.handlerCalls.contains("exportGraphAsJson"), this.handlerCalls::toString);
    }

    @Test
    @DisplayName("Storage switched to memory during a failing knowledge-graph run: the step's failure is rethrown and the wipe logs an IllegalStateException")
    void wipeAfterStorageChangeLogsIllegalStateException() {
        RuntimeException stepFailure = new RuntimeException("step failed");
        Ardoco ardoco = knowledgeGraphRunWithStorageChangingStep(stepFailure);

        ByteArrayOutputStream errBuffer = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errBuffer, true, StandardCharsets.UTF_8));
        RuntimeException thrown;
        try {
            thrown = Assertions.assertThrows(RuntimeException.class, ardoco::run);
        } finally {
            System.setErr(originalErr);
        }
        String log = errBuffer.toString(StandardCharsets.UTF_8);

        Assertions.assertSame(stepFailure, thrown);
        Assertions.assertTrue(log.contains("Failed to wipe the knowledge-graph database after the aborted run"), log);
        Assertions.assertTrue(log.contains(IllegalStateException.class.getName() + ": " + EXPECTED_MESSAGE), log);
        Assertions.assertFalse(log.contains(NullPointerException.class.getName()), log);
    }

    /**
     * Sets up a knowledge-graph run whose only step switches the storage to memory and then throws {@code failure}, if given. The step's
     * lifecycle hooks are intentionally empty.
     */
    @SuppressWarnings("java:S1186") // the test step needs no lifecycle hooks
    private Ardoco knowledgeGraphRunWithStorageChangingStep(RuntimeException failure) {
        PersistenceBridge.setHandler(recordingHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));
        Ardoco ardoco = new Ardoco("storage-change");
        ardoco.addPipelineStep(new AbstractPipelineStep("SwitchStorageToMemory", ardoco.getDataRepository()) {
            @Override
            protected void process() {
                PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
                if (failure != null) {
                    throw failure;
                }
            }

            @Override
            protected void before() {
            }

            @Override
            protected void after() {
            }

            @Override
            protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
            }
        });
        return ardoco;
    }

    private PersistenceHandler recordingHandler() {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            this.handlerCalls.add(method.getName());
            if (method.getReturnType() == String.class) {
                return "{}";
            }
            if (method.getReturnType() == boolean.class) {
                return false;
            }
            if (method.getReturnType() == PersistenceHandler.DatabaseContents.class) {
                return new PersistenceHandler.DatabaseContents(0, false);
            }
            return null;
        });
    }
}
