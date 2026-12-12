/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import java.util.function.BooleanSupplier;

import org.testcontainers.DockerClientFactory;

/**
 * Stops a persistence test before its Testcontainers database starts when Docker is not available, with one message that names Docker as the
 * cause and the option to use a local Neo4j instead, in place of a long Testcontainers stack trace.
 */
final class DockerCheck {

    private DockerCheck() {
    }

    /**
     * Checks with Testcontainers that Docker is available.
     *
     * @throws IllegalStateException if Docker is not available
     */
    static void requireDocker() {
        requireDocker(() -> DockerClientFactory.instance().isDockerAvailable());
    }

    /**
     * Checks that Docker is available.
     *
     * @param dockerAvailable tells whether Docker is available
     * @throws IllegalStateException if Docker is not available
     */
    static void requireDocker(BooleanSupplier dockerAvailable) {
        if (!dockerAvailable.getAsBoolean()) {
            throw new IllegalStateException(
                    "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. Start Docker, or run the tests against a local Neo4j at bolt://127.0.0.1:7687 with -D" + AbstractPersistenceTest.TEST_DATABASE_PROPERTY + "=local.");
        }
    }
}
