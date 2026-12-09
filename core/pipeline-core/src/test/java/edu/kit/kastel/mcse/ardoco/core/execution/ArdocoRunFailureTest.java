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
 * Characterization tests for a knowledge-graph run whose pipeline step fails: the step's failure reaches the caller as the same instance, the
 * database is wiped at the start and again after the failure, and nothing is exported.
 */
class ArdocoRunFailureTest {

    private static final String FAILURE_LOG_MESSAGE = "Run failed; wiping the knowledge-graph database so no partial results are kept";

    private static final List<String> EXPECTED_HANDLER_CALLS = List.of("inspectDatabase", "deleteAllData", "saveRunMetadataStart", "deleteAllData");

    private final List<String> handlerCalls = new ArrayList<>();

    private final List<String> stepCalls = new ArrayList<>();

    @AfterEach
    void resetStorage() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("An Error thrown by a step of a knowledge-graph run propagates as the same instance after the failure wipe, and nothing is exported")
    void errorInStepPropagatesAfterFailureWipe() {
        StepError failure = new StepError();
        Ardoco ardoco = knowledgeGraphRunWithFailingStep(failure);

        String log = runCapturingStandardError(() -> Assertions.assertSame(failure, Assertions.assertThrows(StepError.class, ardoco::run)));

        assertFailureHandled(log);
    }

    @Test
    @DisplayName("A RuntimeException thrown by a step of a knowledge-graph run propagates as the same instance after the failure wipe, and nothing is exported")
    void runtimeExceptionInStepPropagatesAfterFailureWipe() {
        IllegalArgumentException failure = new IllegalArgumentException("simulated step failure");
        Ardoco ardoco = knowledgeGraphRunWithFailingStep(failure);

        String log = runCapturingStandardError(() -> Assertions.assertSame(failure, Assertions.assertThrows(IllegalArgumentException.class, ardoco::run)));

        assertFailureHandled(log);
    }

    private void assertFailureHandled(String log) {
        Assertions.assertEquals(EXPECTED_HANDLER_CALLS, this.handlerCalls);
        Assertions.assertFalse(this.handlerCalls.contains("exportGraphAsJson"), this.handlerCalls::toString);
        Assertions.assertFalse(this.handlerCalls.contains("saveRunMetadataFinish"), this.handlerCalls::toString);
        Assertions.assertEquals(List.of("configure", "before", "process"), this.stepCalls);
        Assertions.assertTrue(log.contains(FAILURE_LOG_MESSAGE), log);
        Assertions.assertFalse(log.contains("Failed to wipe the knowledge-graph database after the aborted run"), log);
    }

    private static String runCapturingStandardError(Runnable action) {
        ByteArrayOutputStream errBuffer = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errBuffer, true, StandardCharsets.UTF_8));
        try {
            action.run();
        } finally {
            System.setErr(originalErr);
        }
        return errBuffer.toString(StandardCharsets.UTF_8);
    }

    private Ardoco knowledgeGraphRunWithFailingStep(Throwable failure) {
        PersistenceBridge.setHandler(recordingHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));
        Ardoco ardoco = new Ardoco("run-failure");
        ardoco.addPipelineStep(new AbstractPipelineStep("FailingStep", ardoco.getDataRepository()) {
            @Override
            protected void process() {
                ArdocoRunFailureTest.this.stepCalls.add("process");
                if (failure instanceof Error error) {
                    throw error;
                }
                throw (RuntimeException) failure;
            }

            @Override
            protected void before() {
                ArdocoRunFailureTest.this.stepCalls.add("before");
            }

            @Override
            protected void after() {
                ArdocoRunFailureTest.this.stepCalls.add("after");
            }

            @Override
            protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
                ArdocoRunFailureTest.this.stepCalls.add("configure");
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

    /** The Error a step of this test throws. */
    private static final class StepError extends Error {
        private static final long serialVersionUID = 1L;

        StepError() {
            super("simulated error in a pipeline step");
        }
    }
}
