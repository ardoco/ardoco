/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.function.BooleanSupplier;

import org.jspecify.annotations.Nullable;
import org.testcontainers.DockerClientFactory;

/**
 * Stops a Neo4j test before its Testcontainers database starts when Docker is not available, with one message that names Docker as the cause
 * instead of a long Testcontainers stack trace. A test module that can also run without Docker passes that alternative, and the message offers it
 * next to starting Docker.
 */
public final class DockerCheck {

    private DockerCheck() {
    }

    /**
     * Checks with Testcontainers that Docker is available.
     *
     * @throws IllegalStateException if Docker is not available
     */
    public static void requireDocker() {
        requireDocker(null, DockerCheck::dockerAvailable);
    }

    /**
     * Checks with Testcontainers that Docker is available.
     *
     * @param alternative what to do instead of starting Docker, as the rest of a sentence
     * @throws IllegalStateException if Docker is not available
     */
    public static void requireDocker(String alternative) {
        requireDocker(alternative, DockerCheck::dockerAvailable);
    }

    /**
     * Checks that Docker is available.
     *
     * @param dockerAvailable tells whether Docker is available
     * @throws IllegalStateException if Docker is not available
     */
    public static void requireDocker(BooleanSupplier dockerAvailable) {
        requireDocker(null, dockerAvailable);
    }

    /**
     * Checks that Docker is available.
     *
     * @param alternative     what to do instead of starting Docker, as the rest of a sentence, or {@code null} if there is no alternative
     * @param dockerAvailable tells whether Docker is available
     * @throws IllegalStateException if Docker is not available
     */
    public static void requireDocker(@Nullable String alternative, BooleanSupplier dockerAvailable) {
        if (!dockerAvailable.getAsBoolean()) {
            String advice = alternative == null ? "Start Docker and run the tests again." : "Start Docker, or " + alternative + ".";
            throw new IllegalStateException(
                    "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. " + advice);
        }
    }

    private static boolean dockerAvailable() {
        return DockerClientFactory.instance().isDockerAvailable();
    }
}
