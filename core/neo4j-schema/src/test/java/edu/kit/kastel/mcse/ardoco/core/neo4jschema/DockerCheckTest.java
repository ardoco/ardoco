/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DockerCheckTest {

    @Test
    @DisplayName("Without Docker the Neo4j tests stop with one message that names Docker as the cause")
    void missingDockerFailsWithClearMessage() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> DockerCheck.requireDocker(() -> false));

        Assertions.assertEquals(
                "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. Start Docker and run the tests again.",
                exception.getMessage());
    }

    @Test
    @DisplayName("With Docker the check lets the Neo4j tests start")
    void availableDockerPasses() {
        Assertions.assertDoesNotThrow(() -> DockerCheck.requireDocker(() -> true));
    }
}
