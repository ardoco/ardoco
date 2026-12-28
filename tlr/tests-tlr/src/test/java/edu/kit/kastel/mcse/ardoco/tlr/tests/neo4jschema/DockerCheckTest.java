/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import java.util.Arrays;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExtendWith;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.DockerCheck;

class DockerCheckTest {

    private static final String MESSAGE = "The Neo4j persistence tests start a throw-away Neo4j in Docker with Testcontainers, but Docker is not available. Start Docker, or run the tests against a local Neo4j at bolt://127.0.0.1:7687 with -Dardoco.neo4j.testDatabase=local.";

    @Test
    @DisplayName("Without Docker and outside CI the persistence test classes are disabled, with the message that names Docker and the local-Neo4j option")
    void missingDockerDisablesTheTests() {
        ConditionEvaluationResult result = PersistenceTestDatabaseCondition.evaluate(false, () -> DockerCheck.evaluate(
                PersistenceTestDatabaseCondition.LOCAL_DATABASE_ALTERNATIVE, () -> false, false));

        Assertions.assertTrue(result.isDisabled());
        Assertions.assertEquals(MESSAGE, result.getReason().orElseThrow());
    }

    @Test
    @DisplayName("Without Docker but with Docker required, the persistence test classes fail with the message")
    void missingDockerFailsWhenDockerIsRequired() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class, () -> PersistenceTestDatabaseCondition.evaluate(false,
                () -> DockerCheck.evaluate(PersistenceTestDatabaseCondition.LOCAL_DATABASE_ALTERNATIVE, () -> false, true)));

        Assertions.assertTrue(exception.getMessage().startsWith(MESSAGE), exception.getMessage());
    }

    @Test
    @DisplayName("With the local Neo4j selected the persistence test classes run without Docker, also where Docker is required")
    void localDatabaseRunsWithoutDocker() {
        ConditionEvaluationResult result = PersistenceTestDatabaseCondition.evaluate(true, () -> DockerCheck.evaluate(
                PersistenceTestDatabaseCondition.LOCAL_DATABASE_ALTERNATIVE, () -> false, true));

        Assertions.assertFalse(result.isDisabled());
    }

    @Test
    @DisplayName("With Docker the persistence test classes run")
    void availableDockerEnablesTheTests() {
        ConditionEvaluationResult result = PersistenceTestDatabaseCondition.evaluate(false, () -> DockerCheck.evaluate(
                PersistenceTestDatabaseCondition.LOCAL_DATABASE_ALTERNATIVE, () -> true, false));

        Assertions.assertFalse(result.isDisabled());
    }

    @Test
    @DisplayName("The persistence test base is guarded by the database condition")
    void persistenceTestBaseIsGuarded() {
        ExtendWith extendWith = AbstractPersistenceTest.class.getDeclaredAnnotation(ExtendWith.class);

        Assertions.assertNotNull(extendWith);
        Assertions.assertTrue(Arrays.asList(extendWith.value()).contains(PersistenceTestDatabaseCondition.class));
    }
}
