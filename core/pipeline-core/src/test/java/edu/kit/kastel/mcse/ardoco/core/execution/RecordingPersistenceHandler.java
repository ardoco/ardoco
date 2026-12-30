/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.lang.reflect.Proxy;
import java.util.List;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;

/**
 * A {@link PersistenceHandler} for the run tests of {@link Ardoco}: it adds the name of every called method to a list and answers a method that
 * returns {@link PersistenceHandler.DatabaseContents} with the given contents, a {@code String} with {@code "{}"}, a {@code boolean} with
 * {@code false} and everything else with {@code null}.
 */
final class RecordingPersistenceHandler {

    private RecordingPersistenceHandler() {
        throw new IllegalAccessError();
    }

    /**
     * Creates the handler.
     *
     * @param calls    receives the name of every called method, in call order
     * @param contents the database contents the handler reports
     * @return the handler
     */
    static PersistenceHandler create(List<String> calls, PersistenceHandler.DatabaseContents contents) {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            calls.add(method.getName());
            if (method.getReturnType() == String.class) {
                return "{}";
            }
            if (method.getReturnType() == boolean.class) {
                return false;
            }
            if (method.getReturnType() == PersistenceHandler.DatabaseContents.class) {
                return contents;
            }
            return null;
        });
    }
}
