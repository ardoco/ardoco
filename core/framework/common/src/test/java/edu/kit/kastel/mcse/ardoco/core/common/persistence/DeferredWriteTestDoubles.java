/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;

/**
 * Test doubles for the tests of the write-behind scope of {@link PersistenceBridge#withDeferredWrites}: a noun mapping that only has an id, and a
 * {@link PersistenceHandler} that records every call as one line.
 */
final class DeferredWriteTestDoubles {

    private DeferredWriteTestDoubles() {
        throw new IllegalAccessError();
    }

    /**
     * Creates a noun mapping that answers {@code getArdocoId} with the given id and every other method with the default value of its return type.
     *
     * @param ardocoId the id of the noun mapping
     * @return the noun mapping
     */
    static NounMapping nounMapping(String ardocoId) {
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
                    return defaultValue(method.getReturnType());
            }
        });
    }

    /**
     * Creates a handler that adds one line per call to {@code calls}: the method name, followed for the write methods by the written ids or the number
     * of written items. The other methods return the default value of their return type.
     *
     * @param calls                        receives one line per call, in call order
     * @param failRecommendedInstanceSaves whether the recommended-instance saves throw after recording the call
     * @return the handler
     */
    static PersistenceHandler recordingHandler(List<String> calls, BooleanSupplier failRecommendedInstanceSaves) {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            switch (method.getName()) {
                case "toString":
                    return "RecordingPersistenceHandler";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                case "saveNounMapping":
                    calls.add("saveNounMapping:" + ((NounMapping) args[0]).getArdocoId());
                    return null;
                case "saveNounMappings":
                    calls.add("saveNounMappings:" + idsOf((Collection<?>) args[0], item -> ((NounMapping) item).getArdocoId()));
                    return null;
                case "deleteNounMapping":
                    calls.add("deleteNounMapping:" + args[0]);
                    return null;
                case "deleteNounMappings":
                    calls.add("deleteNounMappings:" + idsOf((Collection<?>) args[0], String.class::cast));
                    return null;
                case "saveRecommendedInstance":
                    calls.add("saveRecommendedInstance:" + ((RecommendedInstance) args[0]).getId());
                    if (failRecommendedInstanceSaves.getAsBoolean()) {
                        throw new IllegalStateException("simulated database failure");
                    }
                    return null;
                case "saveRecommendedInstances":
                    calls.add("saveRecommendedInstances:" + idsOf((Collection<?>) args[0], item -> ((RecommendedInstance) item).getId()));
                    if (failRecommendedInstanceSaves.getAsBoolean()) {
                        throw new IllegalStateException("simulated database failure");
                    }
                    return null;
                case "saveNamedArchitectureEntities":
                    calls.add("saveNamedArchitectureEntities:" + ((Collection<?>) args[0]).size());
                    return null;
                case "saveTraceLinks":
                    calls.add("saveTraceLinks:" + ((Collection<?>) args[0]).size());
                    return true;
                case "addInconsistencies":
                    calls.add("addInconsistencies:" + ((Collection<?>) args[0]).size());
                    return true;
                default:
                    calls.add(method.getName());
                    return defaultValue(method.getReturnType());
            }
        });
    }

    private static String idsOf(Collection<?> items, Function<Object, String> idExtractor) {
        List<String> ids = new ArrayList<>();
        for (Object item : items) {
            ids.add(idExtractor.apply(item));
        }
        return ids.toString();
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0d;
        }
        if (type == float.class) {
            return 0.0f;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }
}
