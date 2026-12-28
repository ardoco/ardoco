/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Disables a Neo4j test class when Docker is not available, before the class is initialized, so that its Testcontainers database never starts.
 * Where Docker is required (see {@link DockerCheck}), the class fails instead.
 */
public class DockerAvailableCondition implements ExecutionCondition {

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        return DockerCheck.evaluate(null, DockerCheck::dockerAvailable, DockerCheck.dockerRequired());
    }
}
