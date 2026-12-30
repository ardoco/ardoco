/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.function.BooleanSupplier;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.testcontainers.DockerClientFactory;

/**
 * Decides whether the Neo4j tests can start their Testcontainers database. Without Docker the tests are disabled with one message that names
 * Docker as the reason, instead of failing with a long Testcontainers stack trace. On a build server ({@code CI=true}) or with
 * {@code -Dardoco.neo4j.requireDocker=true}, a missing Docker fails the tests instead, so that they cannot be skipped there unnoticed. A test
 * module that can also run without Docker passes that alternative, and the message offers it next to starting Docker.
 */
public final class DockerCheck {

    /** System property that makes a missing Docker fail the Neo4j tests instead of disabling them. */
    public static final String REQUIRE_DOCKER_PROPERTY = "ardoco.neo4j.requireDocker";

    private DockerCheck() {
    }

    /**
     * Evaluates whether the Neo4j tests can run.
     *
     * @param alternative     what to do instead of starting Docker, as the rest of a sentence, or {@code null} if there is no alternative
     * @param dockerAvailable tells whether Docker is available
     * @param dockerRequired  whether a missing Docker fails the tests instead of disabling them
     * @return enabled if Docker is available, otherwise disabled with the message as reason
     * @throws IllegalStateException if Docker is not available but required
     */
    public static ConditionEvaluationResult evaluate(@Nullable String alternative, BooleanSupplier dockerAvailable, boolean dockerRequired) {
        if (dockerAvailable.getAsBoolean()) {
            return ConditionEvaluationResult.enabled("Docker is available");
        }
        String advice = alternative == null ? "Start Docker and run the tests again." : "Start Docker, or " + alternative + ".";
        String message = "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. " + advice;
        if (dockerRequired) {
            throw new IllegalStateException(message + " Docker is required because CI=true or -D" + REQUIRE_DOCKER_PROPERTY + "=true is set.");
        }
        return ConditionEvaluationResult.disabled(message);
    }

    /** {@return whether Testcontainers finds a running Docker} */
    public static boolean dockerAvailable() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    /** {@return whether a missing Docker fails the Neo4j tests: on a build server or with the system property} */
    public static boolean dockerRequired() {
        return dockerRequired(System.getenv("CI"), System.getProperty(REQUIRE_DOCKER_PROPERTY));
    }

    static boolean dockerRequired(@Nullable String ciVariable, @Nullable String requireDockerProperty) {
        return "true".equalsIgnoreCase(ciVariable) || "true".equalsIgnoreCase(requireDockerProperty);
    }
}
