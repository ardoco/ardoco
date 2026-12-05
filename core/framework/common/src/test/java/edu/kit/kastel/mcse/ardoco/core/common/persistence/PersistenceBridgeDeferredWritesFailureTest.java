/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;

/**
 * Characterization tests for a write-behind scope of {@link PersistenceBridge#withDeferredWrites} whose body fails: the failure propagates as
 * the same instance, the collected writes are discarded, and the next scope starts empty and flushes its own writes at its end.
 */
class PersistenceBridgeDeferredWritesFailureTest {

    private final List<String> calls = new ArrayList<>();

    @BeforeEach
    void setUp() {
        PersistenceBridge.setHandler(recordingHandler(this.calls));
        configure("knowledgegraph");
    }

    @AfterEach
    void tearDown() {
        PersistenceBridge.clearHandler();
        configure("memory");
    }

    @Test
    @DisplayName("An Error in the scope body propagates as the same instance, nothing is flushed, and the next scope flushes only its own writes")
    void errorInBodyDiscardsWritesAndNextScopeFlushes() {
        BodyError failure = new BodyError();

        BodyError thrown = Assertions.assertThrows(BodyError.class, () -> PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.saveNounMapping(nounMapping("discarded"));
            PersistenceBridge.deleteNounMapping("discarded-deletion");
            throw failure;
        }));

        Assertions.assertSame(failure, thrown);
        Assertions.assertTrue(this.calls.isEmpty(), this.calls::toString);
        assertNextScopeFlushesOnlyItsOwnWrites();
    }

    @Test
    @DisplayName("A RuntimeException in the scope body propagates as the same instance, nothing is flushed, and the next scope flushes only its own writes")
    void runtimeExceptionInBodyDiscardsWritesAndNextScopeFlushes() {
        IllegalStateException failure = new IllegalStateException("simulated failure in the scope body");

        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, () -> PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.saveNounMapping(nounMapping("discarded"));
            PersistenceBridge.deleteNounMapping("discarded-deletion");
            throw failure;
        }));

        Assertions.assertSame(failure, thrown);
        Assertions.assertTrue(this.calls.isEmpty(), this.calls::toString);
        assertNextScopeFlushesOnlyItsOwnWrites();
    }

    private void assertNextScopeFlushesOnlyItsOwnWrites() {
        String result = PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.saveNounMapping(nounMapping("kept"));
            PersistenceBridge.deleteNounMapping("kept-deletion");
            Assertions.assertTrue(this.calls.isEmpty(), "The writes of the new scope must be deferred to its end");
            return "result";
        });

        Assertions.assertEquals("result", result);
        Assertions.assertEquals(List.of("saveNounMappings:[kept]", "deleteNounMappings:[kept-deletion]"), this.calls);
    }

    private static void configure(String storage) {
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", storage));
    }

    private static NounMapping nounMapping(String ardocoId) {
        return (NounMapping) Proxy.newProxyInstance(NounMapping.class.getClassLoader(), new Class<?>[] { NounMapping.class }, (proxy, method, args) -> {
            switch (method.getName()) {
                case "getArdocoId":
                    return ardocoId;
                case "toString":
                    return "NounMapping[" + ardocoId + "]";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                default:
                    return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
            }
        });
    }

    private static PersistenceHandler recordingHandler(List<String> calls) {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            switch (method.getName()) {
                case "toString":
                    return "RecordingPersistenceHandler";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                case "saveNounMappings":
                    calls.add("saveNounMappings:" + idsOf((Collection<?>) args[0]));
                    return null;
                case "deleteNounMappings":
                    calls.add("deleteNounMappings:" + args[0]);
                    return null;
                default:
                    calls.add(method.getName());
                    return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
            }
        });
    }

    private static String idsOf(Collection<?> nounMappings) {
        List<String> ids = new ArrayList<>();
        for (Object nounMapping : nounMappings) {
            ids.add(((NounMapping) nounMapping).getArdocoId());
        }
        return ids.toString();
    }

    /** The Error a scope body of this test throws. */
    private static final class BodyError extends Error {
        private static final long serialVersionUID = 1L;

        BodyError() {
            super("simulated error in the scope body");
        }
    }
}
