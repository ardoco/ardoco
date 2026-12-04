/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema;

import java.lang.reflect.Constructor;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandlerProvider;

/**
 * The provider keeps the connection properties of its running Spring context, including the password, in a record. The record's {@code toString}
 * must not show the password.
 */
class Neo4jPersistenceHandlerProviderTest {

    @Test
    @DisplayName("The toString of the provider's active context shows the uri and username but not the password")
    void activeContextToStringHidesThePassword() throws ReflectiveOperationException {
        String uri = "bolt://127.0.0.1:7687";
        String password = "provider-test-secret-" + System.nanoTime();
        ImmutableSortedMap<String, String> properties = SortedMaps.immutable.with(PersistenceHandlerProvider.PROPERTY_URI, uri,
                PersistenceHandlerProvider.PROPERTY_USERNAME, "neo4j", PersistenceHandlerProvider.PROPERTY_PASSWORD, password);

        Class<?> activeContextClass = Class.forName(Neo4jPersistenceHandlerProvider.class.getName() + "$ActiveContext");
        Constructor<?> constructor = activeContextClass.getDeclaredConstructor(ConfigurableApplicationContext.class, ImmutableSortedMap.class);
        constructor.setAccessible(true);
        String text = constructor.newInstance(null, properties).toString();

        Assertions.assertFalse(text.contains(password), "the password must not appear in the toString");
        Assertions.assertTrue(text.contains(uri), text);
    }
}
