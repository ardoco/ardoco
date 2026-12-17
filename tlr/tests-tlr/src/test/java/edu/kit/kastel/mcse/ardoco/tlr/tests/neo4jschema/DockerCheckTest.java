/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.DockerCheck;

class DockerCheckTest {

    @Test
    @DisplayName("Without Docker the persistence tests stop with one message that names Docker as the cause and the local-Neo4j option")
    void missingDockerFailsWithClearMessage() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> DockerCheck.requireDocker(
                AbstractPersistenceTest.LOCAL_DATABASE_ALTERNATIVE, () -> false));

        Assertions.assertEquals(
                "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. Start Docker, or run the tests against a local Neo4j at bolt://127.0.0.1:7687 with -Dardoco.neo4j.testDatabase=local.",
                exception.getMessage());
    }

    @Test
    @DisplayName("With Docker the check lets the persistence tests start")
    void availableDockerPasses() {
        Assertions.assertDoesNotThrow(() -> DockerCheck.requireDocker(AbstractPersistenceTest.LOCAL_DATABASE_ALTERNATIVE, () -> true));
    }
}
