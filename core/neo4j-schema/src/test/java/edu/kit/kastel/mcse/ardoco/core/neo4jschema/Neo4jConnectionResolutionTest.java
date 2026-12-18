/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandlerProvider;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;

/**
 * How {@link Neo4jPersistenceHandlerProvider} resolves its connection settings, without a database: the configuration keys
 * {@code Neo4jPersistenceHandlerProvider::uri|username|password} win over the environment variables {@code NEO4J_URI|USERNAME|PASSWORD}, which win
 * over the defaults; a blank value counts as not set; the password is optional and never part of the connection key or the location.
 */
class Neo4jConnectionResolutionTest {

    private static final String KEY_URI = "Neo4jPersistenceHandlerProvider::uri";
    private static final String KEY_USERNAME = "Neo4jPersistenceHandlerProvider::username";
    private static final String KEY_PASSWORD = "Neo4jPersistenceHandlerProvider::password";

    private final Neo4jPersistenceHandlerProvider provider = new Neo4jPersistenceHandlerProvider();

    @Test
    @DisplayName("The configuration keys win over the environment variables")
    void configurationKeysWinOverTheEnvironment() {
        var configuration = SortedMaps.immutable.with(KEY_URI, "bolt://configured.invalid:7687", KEY_USERNAME, "configured-user", KEY_PASSWORD,
                "configured-secret");
        PersistenceHandlerProvider.Connection withoutEnvironment;
        PersistenceHandlerProvider.Connection withEnvironment;
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            withoutEnvironment = this.provider.connection(configuration);
            stubEnvironment(environment, "bolt://environment.invalid:7687", "environment-user", "environment-secret");
            withEnvironment = this.provider.connection(configuration);
        }

        Assertions.assertEquals("bolt://configured.invalid:7687 as configured-user", withEnvironment.location());
        Assertions.assertEquals(withoutEnvironment, withEnvironment);
    }

    @Test
    @DisplayName("The environment variables win over the defaults")
    void environmentWinsOverTheDefaults() {
        PersistenceHandlerProvider.Connection connection;
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            stubEnvironment(environment, "bolt://environment.invalid:7687", "environment-user", "environment-secret");
            connection = this.provider.connection(SortedMaps.immutable.empty());
        }

        Assertions.assertEquals("bolt://environment.invalid:7687 as environment-user", connection.location());
        Assertions.assertFalse(connection.key().contains("environment-secret"), connection.key());
    }

    @Test
    @DisplayName("Without configuration and environment the default uri is used without authentication; the key ends with -")
    void defaultsWithoutAPasswordMeanNoAuthentication() {
        PersistenceHandlerProvider.Connection connection;
        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            connection = this.provider.connection(SortedMaps.immutable.empty());
        }

        Assertions.assertEquals("bolt://127.0.0.1:7687 without authentication", connection.location());
        Assertions.assertTrue(connection.key().endsWith("-"), connection.key());
    }

    @Test
    @DisplayName("A blank uri, username or password counts as not set, in the configuration and in the environment")
    void blankValuesCountAsNotSet() {
        ImmutableSortedMap<String, String> blankConfiguration = SortedMaps.immutable.with(KEY_URI, "  ", KEY_USERNAME, "", KEY_PASSWORD, " ");
        PersistenceHandlerProvider.Connection defaults;
        PersistenceHandlerProvider.Connection blankEverywhere;
        PersistenceHandlerProvider.Connection blankConfigurationWithEnvironment;
        PersistenceHandlerProvider.Connection environmentOnly;
        try (MockedStatic<Environment> environment = Mockito.mockStatic(Environment.class)) {
            defaults = this.provider.connection(SortedMaps.immutable.empty());
            stubEnvironment(environment, " ", "", "  ");
            blankEverywhere = this.provider.connection(blankConfiguration);
            stubEnvironment(environment, "bolt://environment.invalid:7687", "environment-user", "environment-secret");
            blankConfigurationWithEnvironment = this.provider.connection(blankConfiguration);
            environmentOnly = this.provider.connection(SortedMaps.immutable.empty());
        }

        Assertions.assertEquals(defaults, blankEverywhere);
        Assertions.assertEquals("bolt://127.0.0.1:7687 without authentication", blankEverywhere.location());
        Assertions.assertEquals(environmentOnly, blankConfigurationWithEnvironment);
    }

    @Test
    @DisplayName("With a password the key differs and contains no password, and the location names the username but not the password")
    void passwordIsOnlyADigestInTheKeyAndNeverInTheLocation() {
        String password = "resolution-test-secret-" + System.nanoTime();
        PersistenceHandlerProvider.Connection withoutPassword;
        PersistenceHandlerProvider.Connection withPassword;
        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            withoutPassword = this.provider.connection(SortedMaps.immutable.with(KEY_USERNAME, "resolution-user"));
            withPassword = this.provider.connection(SortedMaps.immutable.with(KEY_USERNAME, "resolution-user", KEY_PASSWORD, password));
        }

        Assertions.assertNotEquals(withoutPassword.key(), withPassword.key());
        Assertions.assertFalse(withPassword.key().contains(password), withPassword.key());
        Assertions.assertFalse(withPassword.key().endsWith("-"), withPassword.key());
        Assertions.assertTrue(withPassword.location().contains("resolution-user"), withPassword.location());
        Assertions.assertFalse(withPassword.location().contains(password), withPassword.location());
        Assertions.assertFalse(withPassword.toString().contains(password), withPassword.toString());
    }

    private static void stubEnvironment(MockedStatic<Environment> environment, String uri, String username, String password) {
        environment.when(() -> Environment.getEnv("NEO4J_URI")).thenReturn(uri);
        environment.when(() -> Environment.getEnv("NEO4J_USERNAME")).thenReturn(username);
        environment.when(() -> Environment.getEnv("NEO4J_PASSWORD")).thenReturn(password);
    }
}
