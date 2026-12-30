/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.Arrays;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExtendWith;

class DockerCheckTest {

    private static final String MESSAGE = "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. Start Docker and run the tests again.";

    @Test
    @DisplayName("Without Docker and outside CI the Neo4j test classes are disabled, with the message that names Docker as the reason")
    void missingDockerDisablesTheTests() {
        ConditionEvaluationResult result = DockerCheck.evaluate(null, () -> false, false);

        Assertions.assertTrue(result.isDisabled());
        Assertions.assertEquals(MESSAGE, result.getReason().orElseThrow());
    }

    @Test
    @DisplayName("Without Docker but with Docker required, the Neo4j test classes fail with the message that names Docker")
    void missingDockerFailsWhenDockerIsRequired() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> DockerCheck.evaluate(null, () -> false, true));

        Assertions.assertEquals(MESSAGE + " Docker is required because CI=true or -Dardoco.neo4j.requireDocker=true is set.", exception.getMessage());
    }

    @Test
    @DisplayName("With Docker the Neo4j test classes run, whether Docker is required or not")
    void availableDockerEnablesTheTests() {
        Assertions.assertFalse(DockerCheck.evaluate(null, () -> true, false).isDisabled());
        Assertions.assertFalse(DockerCheck.evaluate(null, () -> true, true).isDisabled());
    }

    @Test
    @DisplayName("Docker is required when the variable CI or the property ardoco.neo4j.requireDocker is true")
    void dockerIsRequiredOnCiOrWithTheProperty() {
        Assertions.assertTrue(DockerCheck.dockerRequired("true", null));
        Assertions.assertTrue(DockerCheck.dockerRequired(null, "true"));
        Assertions.assertFalse(DockerCheck.dockerRequired(null, null));
        Assertions.assertFalse(DockerCheck.dockerRequired("false", "false"));
    }

    @Test
    @DisplayName("The Neo4j test base and the service-loader test are guarded by the Docker condition")
    void neo4jTestClassesAreGuarded() {
        Assertions.assertTrue(guardedByDockerCondition(AbstractNeo4jTest.class));
        Assertions.assertTrue(guardedByDockerCondition(PersistenceBridgeServiceLoaderTest.class));
    }

    private static boolean guardedByDockerCondition(Class<?> testClass) {
        ExtendWith extendWith = testClass.getDeclaredAnnotation(ExtendWith.class);
        return extendWith != null && Arrays.asList(extendWith.value()).contains(DockerAvailableCondition.class);
    }
}
