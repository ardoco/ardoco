/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import java.util.function.Supplier;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.DockerCheck;

/**
 * Decides before a persistence test class is initialized whether its database is available. With the local Neo4j selected
 * ({@code -Dardoco.neo4j.testDatabase=local}) the class runs without Docker. Otherwise it needs Docker for its Testcontainers database: without
 * Docker the class is disabled with a message that also offers the local Neo4j, or fails where Docker is required (see {@link DockerCheck}).
 */
public class PersistenceTestDatabaseCondition implements ExecutionCondition {

    /** What the message of the Docker check offers instead of starting Docker: the local database. */
    static final String LOCAL_DATABASE_ALTERNATIVE = "run the tests against a local Neo4j at bolt://127.0.0.1:7687 with -D" + AbstractPersistenceTest.TEST_DATABASE_PROPERTY + "=local";

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        boolean useLocalDatabase = "local".equalsIgnoreCase(System.getProperty(AbstractPersistenceTest.TEST_DATABASE_PROPERTY, "container"));
        return evaluate(useLocalDatabase, () -> DockerCheck.evaluate(LOCAL_DATABASE_ALTERNATIVE, DockerCheck::dockerAvailable, DockerCheck.dockerRequired()));
    }

    static ConditionEvaluationResult evaluate(boolean useLocalDatabase, Supplier<ConditionEvaluationResult> dockerCheck) {
        if (useLocalDatabase) {
            return ConditionEvaluationResult.enabled("the local Neo4j is selected, Docker is not needed");
        }
        return dockerCheck.get();
    }
}
