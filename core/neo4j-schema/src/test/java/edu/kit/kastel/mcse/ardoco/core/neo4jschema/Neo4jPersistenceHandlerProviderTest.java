/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.lang.reflect.Constructor;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The provider keeps the connection settings of its running Spring context, including the password, in a record. The record's {@code toString}
 * must not show the password.
 */
class Neo4jPersistenceHandlerProviderTest {

    @Test
    @DisplayName("The toString of the provider's active context shows the uri and username but not the password")
    void activeContextToStringHidesThePassword() throws ReflectiveOperationException {
        String uri = "bolt://127.0.0.1:7687";
        String password = "provider-test-secret-" + System.nanoTime();

        Class<?> settingsClass = Class.forName(Neo4jPersistenceHandlerProvider.class.getName() + "$ConnectionSettings");
        Constructor<?> settingsConstructor = settingsClass.getDeclaredConstructor(String.class, String.class, String.class);
        settingsConstructor.setAccessible(true);
        Object settings = settingsConstructor.newInstance(uri, "provider-test-user", password);

        Class<?> activeContextClass = Class.forName(Neo4jPersistenceHandlerProvider.class.getName() + "$ActiveContext");
        Constructor<?> constructor = activeContextClass.getDeclaredConstructor(ConfigurableApplicationContext.class, settingsClass);
        constructor.setAccessible(true);
        String text = constructor.newInstance(null, settings).toString();

        Assertions.assertFalse(text.contains(password), "the password must not appear in the toString");
        Assertions.assertTrue(text.contains(uri), text);
        Assertions.assertTrue(text.contains("provider-test-user"), text);
    }
}
