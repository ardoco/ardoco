/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema;

import java.util.function.BooleanSupplier;

import org.testcontainers.DockerClientFactory;

/**
 * Stops a Neo4j test before its Testcontainers database starts when Docker is not available, with one message that names Docker as the cause
 * instead of a long Testcontainers stack trace.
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
                    "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. Start Docker and run the tests again.");
        }
    }
}
