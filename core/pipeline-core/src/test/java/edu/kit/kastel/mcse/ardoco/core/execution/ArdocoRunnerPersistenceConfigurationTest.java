/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.lang.reflect.Proxy;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;

/**
 * Runners apply their persistence settings through {@code ArdocoRunner.applyPersistenceConfiguration}. Uses a handler registered from outside, so no
 * database is involved.
 */
class ArdocoRunnerPersistenceConfigurationTest {

    @AfterEach
    void resetStorage() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("The runner helper applies storage=knowledgegraph to the persistence bridge")
    void helperAppliesTheStorage() {
        PersistenceBridge.setHandler(noOpHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());

        new ConfiguringRunner().setUp(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));

        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
    }

    private static PersistenceHandler noOpHandler() {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> method.getReturnType() == boolean.class ? Boolean.FALSE : null);
    }

    private static final class ConfiguringRunner extends ArdocoRunner {
        ConfiguringRunner() {
            super("runner-persistence-configuration");
        }

        void setUp(ImmutableSortedMap<String, String> additionalConfigs) {
            applyPersistenceConfiguration(additionalConfigs);
        }
    }
}
