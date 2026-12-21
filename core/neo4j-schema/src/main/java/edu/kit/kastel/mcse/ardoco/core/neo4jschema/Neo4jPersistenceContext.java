/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Lean Spring Boot application that bootstraps Neo4j persistence: {@link Neo4jPersistenceHandlerProvider} starts it on the production
 * {@link edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandlerProvider} path, and the persistence tests start it with
 * {@code @SpringBootTest(classes = Neo4jPersistenceContext.class)}.
 *
 * <p>The context is scoped to this module's own
 * package: every bean it needs ({@link Neo4jPersistenceHandler}, the persistence services, the repositories,
 * {@link Neo4jBridgeActivator}, {@link Neo4jInitializer}) lives under {@code edu.kit.kastel.mcse.ardoco.core.neo4jschema}, and
 * nothing outside it has Spring beans (checked when this was introduced). Scoping narrowly keeps the context cheap to
 * start and avoids pulling in unrelated classes from the wider ArDoCo codebase.
 *
 * @see Neo4jPersistenceHandlerProvider
 */
@SpringBootApplication(scanBasePackages = "edu.kit.kastel.mcse.ardoco.core.neo4jschema")
public class Neo4jPersistenceContext {
}
