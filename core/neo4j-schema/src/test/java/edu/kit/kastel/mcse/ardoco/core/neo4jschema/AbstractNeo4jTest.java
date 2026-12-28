/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.Neo4jContainer;

@ExtendWith(DockerAvailableCondition.class)
public abstract class AbstractNeo4jTest {
    /** Neo4j image of every Testcontainers database in this module. */
    static final String NEO4J_IMAGE = "neo4j:5.26.28";

    static final Neo4jContainer<?> neo4jContainer = new Neo4jContainer<>(NEO4J_IMAGE).withReuse(true);

    static {
        neo4jContainer.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.neo4j.uri", neo4jContainer::getBoltUrl);
        registry.add("spring.neo4j.authentication.username", () -> "neo4j");
        registry.add("spring.neo4j.authentication.password", neo4jContainer::getAdminPassword);
        registry.add("ardoco.persistence.neo4j.enabled", () -> "true");
    }

}
