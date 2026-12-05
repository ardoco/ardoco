/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;

/**
 * A handler registered from outside (a test or the Spring activator) is used without a provider lookup, so the bridge does not know where it
 * connects. The settings and the start-of-run messages must then say that the handler was registered from outside instead of showing a default
 * uri.
 */
class ArdocoExternalHandlerLocationTest {

    private static final String DEFAULT_URI = "bolt://127.0.0.1:7687";

    private final List<String> handlerCalls = new ArrayList<>();

    @AfterEach
    void resetStorage() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("With a handler registered from outside, the location of the settings says so and shows no default uri")
    void locationOfAnExternalHandlerSaysSo() {
        PersistenceBridge.setHandler(handlerWithContents(new PersistenceHandler.DatabaseContents(0, false)));
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));

        var settings = Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings());

        Assertions.assertTrue(settings.location().contains("registered from outside"), settings.location());
        Assertions.assertFalse(settings.location().contains(DEFAULT_URI), settings.location());
    }

    @Test
    @DisplayName("With a handler registered from outside, the refusal of foreign data names that location and no default uri")
    void refusalOfForeignDataNamesTheExternalLocation() {
        PersistenceBridge.setHandler(handlerWithContents(new PersistenceHandler.DatabaseContents(3, false)));
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph"));
        var settings = Assertions.assertInstanceOf(PersistenceBridge.Settings.KnowledgeGraph.class, PersistenceBridge.currentSettings());
        Ardoco ardoco = new Ardoco("external-handler-location");

        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, ardoco::run);

        Assertions.assertTrue(thrown.getMessage().contains("The database at " + settings.location() + " is not empty"), thrown.getMessage());
        Assertions.assertFalse(thrown.getMessage().contains(DEFAULT_URI), thrown.getMessage());
        Assertions.assertFalse(this.handlerCalls.contains("deleteAllData"), this.handlerCalls::toString);
    }

    private PersistenceHandler handlerWithContents(PersistenceHandler.DatabaseContents contents) {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            this.handlerCalls.add(method.getName());
            if (method.getReturnType() == PersistenceHandler.DatabaseContents.class) {
                return contents;
            }
            if (method.getReturnType() == String.class) {
                return "{}";
            }
            return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
        });
    }
}
