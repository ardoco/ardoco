/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.Map;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.neo4j.driver.AuthToken;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Session;
import org.testcontainers.containers.Neo4jContainer;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;

/**
 * Verifies the production bootstrap path: {@link PersistenceBridge} finding and using
 * {@link Neo4jPersistenceHandlerProvider} through {@link java.util.ServiceLoader}, with no test-provided Spring
 * context. Every other test in this module wires its own {@code @SpringBootTest} context and so never exercises this
 * path; here {@link PersistenceBridge} starts (and owns) the context itself, exactly as a runner would.
 */
@Deterministic
@ExtendWith(DockerAvailableCondition.class)
class PersistenceBridgeServiceLoaderTest {

    private static Neo4jContainer<?> container;
    private static Neo4jContainer<?> containerWithoutAuthentication;

    @BeforeAll
    static void startContainer() {
        container = new Neo4jContainer<>(AbstractNeo4jTest.NEO4J_IMAGE).withReuse(true);
        container.start();
        containerWithoutAuthentication = new Neo4jContainer<>(AbstractNeo4jTest.NEO4J_IMAGE).withoutAuthentication();
        containerWithoutAuthentication.start();
    }

    @AfterAll
    static void resetProvider() {
        Neo4jPersistenceHandlerProvider.resetForTesting();
        if (containerWithoutAuthentication != null) {
            containerWithoutAuthentication.stop();
        }
    }

    @AfterEach
    void resetBridge() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
        Neo4jPersistenceHandlerProvider.resetForTesting();
    }

    @Test
    @DisplayName("storage=knowledgegraph bootstraps a Neo4jPersistenceHandler via ServiceLoader, connected to this container (not e.g. a live Neo4j Desktop)")
    void bootstrapsHandlerViaServiceLoader() {
        PersistenceBridge.clearHandler();

        PersistenceBridge.getInstance().applyConfiguration(configFor(container.getBoltUrl(), "neo4j", container.getAdminPassword()));

        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
        PersistenceHandler handler = PersistenceBridge.requireHandler();
        Assertions.assertInstanceOf(Neo4jPersistenceHandler.class, handler);

        // A property-precedence bug once caused the provider to silently connect to a live Neo4j Desktop instance
        // instead of this container (the module's bundled application.properties won over the programmatic
        // connection settings). Prove the handler is actually talking to THIS
        // container: write a distinctive marker through the handler, then read it back via a completely separate
        // direct driver connection to the container's own (randomly assigned) port.
        String marker = "service-loader-smoke-test-marker-" + System.nanoTime();
        handler.saveProjectMetadata(marker, "x");
        try (Driver directDriver = GraphDatabase.driver(container.getBoltUrl(), AuthTokens.basic("neo4j", container.getAdminPassword()))) {
            try (Session session = directDriver.session()) {
                long count = session.run("MATCH (p:Project {projectName: $name}) RETURN count(p) AS c", Map.of("name", marker)).single().get("c").asLong();
                Assertions.assertEquals(1, count, "the handler must be writing to this Testcontainers instance, not e.g. a live Neo4j Desktop");
            }
        }
    }

    @Test
    @DisplayName("storage=knowledgegraph without a password connects without authentication to a Neo4j started with NEO4J_AUTH=none")
    void noPasswordConnectsWithoutAuthentication() {
        PersistenceBridge.clearHandler();
        String boltUrl = containerWithoutAuthentication.getBoltUrl();
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "Neo4jPersistenceHandlerProvider::uri", boltUrl);

        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            PersistenceBridge.getInstance().applyConfiguration(config);
        }

        String marker = "no-password-marker-" + System.nanoTime();
        PersistenceBridge.requireHandler().saveProjectMetadata(marker, "x");
        Assertions.assertEquals(1, countProjects(boltUrl, AuthTokens.none(), marker), "the marker must be in the database without authentication");
    }

    @Test
    @DisplayName("storage=knowledgegraph with an empty password connects without authentication to a Neo4j started with NEO4J_AUTH=none")
    void emptyPasswordConnectsWithoutAuthentication() {
        PersistenceBridge.clearHandler();
        String boltUrl = containerWithoutAuthentication.getBoltUrl();

        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            PersistenceBridge.getInstance().applyConfiguration(configFor(boltUrl, "neo4j", ""));
        }

        String marker = "empty-password-marker-" + System.nanoTime();
        PersistenceBridge.requireHandler().saveProjectMetadata(marker, "x");
        Assertions.assertEquals(1, countProjects(boltUrl, AuthTokens.none(), marker), "the marker must be in the database without authentication");
    }

    @Test
    @DisplayName("storage=knowledgegraph without a password against a Neo4j with authentication fails to connect, with a message naming the uri")
    void noPasswordAgainstAuthenticatedDatabaseFails() {
        PersistenceBridge.clearHandler();
        String boltUrl = container.getBoltUrl();
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "Neo4jPersistenceHandlerProvider::uri", boltUrl);
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(config));

            Assertions.assertTrue(exception.getMessage().contains("could not connect to Neo4j at " + boltUrl), exception.getMessage());
            Assertions.assertFalse(exception.getMessage().contains(container.getAdminPassword()), "the password must never appear in an error message");
            Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
        }
    }

    @Test
    @DisplayName("storage=knowledgegraph with a blank username and a password uses the default username and authenticates")
    void blankUsernameUsesTheDefaultUsername() {
        PersistenceBridge.clearHandler();
        String boltUrl = container.getBoltUrl();

        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class)) {
            PersistenceBridge.getInstance().applyConfiguration(configFor(boltUrl, "", container.getAdminPassword()));
        }

        String marker = "blank-username-marker-" + System.nanoTime();
        PersistenceBridge.requireHandler().saveProjectMetadata(marker, "x");
        Assertions.assertEquals(1, countProjects(boltUrl, container.getAdminPassword(), marker), "the marker must be written to the database");
        deleteProjects(boltUrl, container.getAdminPassword(), marker);
    }

    @Test
    @DisplayName("storage=knowledgegraph with a bad connection aborts with a clear message, never containing the password")
    void badConnectionAborts() {
        PersistenceBridge.clearHandler();

        ImmutableSortedMap<String, String> configWithBadUri = configFor("bolt://127.0.0.1:1", "neo4j", "wrong-password");
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(configWithBadUri));
        Assertions.assertTrue(exception.getMessage().contains("bolt://127.0.0.1:1"), "message should name the attempted URI");
        Assertions.assertFalse(exception.getMessage().contains("wrong-password"), "the password must never appear in an error message");
    }

    @Test
    @DisplayName("The old key PersistenceBridge::neo4jUri is rejected with a message naming Neo4jPersistenceHandlerProvider::uri, before any connection")
    void oldUriKeyIsRejected() {
        PersistenceBridge.clearHandler();
        var config = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph", "PersistenceBridge::neo4jUri", container.getBoltUrl());
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class, () -> bridge.applyConfiguration(config));

        Assertions.assertTrue(exception.getMessage().contains("PersistenceBridge::neo4jUri"), exception.getMessage());
        Assertions.assertTrue(exception.getMessage().contains("Neo4jPersistenceHandlerProvider::uri"), exception.getMessage());
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());
    }

    @Test
    @DisplayName("A run configured for a second database after a first one writes to the second database")
    void changedConnectionSettingsRebootstrapTheHandler() {
        try (Neo4jContainer<?> second = new Neo4jContainer<>(AbstractNeo4jTest.NEO4J_IMAGE)) {
            second.start();
            PersistenceBridge.clearHandler();
            PersistenceBridge.getInstance().applyConfiguration(configFor(container.getBoltUrl(), "neo4j", container.getAdminPassword()));
            PersistenceBridge.getInstance().applyConfiguration(configFor(second.getBoltUrl(), "neo4j", second.getAdminPassword()));

            String marker = "rebootstrap-marker-" + System.nanoTime();
            PersistenceBridge.requireHandler().saveProjectMetadata(marker, "x");

            Assertions.assertEquals(1, countProjects(second.getBoltUrl(), second.getAdminPassword(), marker), "the marker must be in the second database");
            Assertions.assertEquals(0, countProjects(container.getBoltUrl(), container.getAdminPassword(), marker),
                    "the marker must not be in the first " + "database");
        }
    }

    @Test
    @DisplayName("An unreachable database configured twice fails both times")
    void unreachableDatabaseFailsEveryTime() {
        PersistenceBridge.clearHandler();
        ImmutableSortedMap<String, String> configWithBadUri = configFor("bolt://127.0.0.1:1", "neo4j", "wrong-password");
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(configWithBadUri));
        Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(configWithBadUri));
    }

    @Test
    @DisplayName("A failed bootstrap after a good one leaves no handler, so configuring the good database again bootstraps a working handler")
    void failedBootstrapAfterGoodOneClearsTheHandler() {
        PersistenceBridge.clearHandler();
        ImmutableSortedMap<String, String> goodConfig = configFor(container.getBoltUrl(), "neo4j", container.getAdminPassword());
        ImmutableSortedMap<String, String> configWithBadUri = configFor("bolt://127.0.0.1:1", "neo4j", "wrong-password");
        PersistenceBridge bridge = PersistenceBridge.getInstance();

        bridge.applyConfiguration(goodConfig);
        PersistenceHandler first = PersistenceBridge.requireHandler();
        Assertions.assertThrows(IllegalStateException.class, () -> bridge.applyConfiguration(configWithBadUri));
        Assertions.assertThrows(IllegalStateException.class, PersistenceBridge::requireHandler, "no handler may be available after the failed bootstrap");
        bridge.applyConfiguration(goodConfig);
        Assertions.assertNotSame(first, PersistenceBridge.requireHandler(), "the failed bootstrap must drop the old handler, so a new one is bootstrapped");

        String marker = "rebootstrap-after-failure-marker-" + System.nanoTime();
        PersistenceBridge.requireHandler().saveProjectMetadata(marker, "x");
        Assertions.assertEquals(1, countProjects(container.getBoltUrl(), container.getAdminPassword(), marker), "the marker must be written to the database");
        deleteProjects(container.getBoltUrl(), container.getAdminPassword(), marker);
    }

    private static long countProjects(String boltUrl, String password, String projectName) {
        return countProjects(boltUrl, AuthTokens.basic("neo4j", password), projectName);
    }

    private static long countProjects(String boltUrl, AuthToken authToken, String projectName) {
        try (Driver directDriver = GraphDatabase.driver(boltUrl, authToken); Session session = directDriver.session()) {
            return session.run("MATCH (p:Project {projectName: $name}) RETURN count(p) AS c", Map.of("name", projectName)).single().get("c").asLong();
        }
    }

    private static void deleteProjects(String boltUrl, String password, String projectName) {
        try (Driver directDriver = GraphDatabase.driver(boltUrl, AuthTokens.basic("neo4j", password)); Session session = directDriver.session()) {
            session.run("MATCH (p:Project {projectName: $name}) DETACH DELETE p", Map.of("name", projectName)).consume();
        }
    }

    private static ImmutableSortedMap<String, String> configFor(String uri, String username, String password) {
        return SortedMaps.immutable.with(//
                "PersistenceBridge::storage", "knowledgegraph", //
                "Neo4jPersistenceHandlerProvider::uri", uri, //
                "Neo4jPersistenceHandlerProvider::username", username, //
                "Neo4jPersistenceHandlerProvider::password", password);
    }
}
