/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.List;
import java.util.TreeSet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityOccurrence;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityToModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ArchitectureModelFactory;
import edu.kit.kastel.mcse.ardoco.naer.model.NamedEntityType;

/**
 * Saving a named entity again with fewer occurrences deletes the node of an occurrence it no longer has, unless another entity still has the occurrence
 * or a trace link still starts at it.
 */
@SpringBootTest(classes = Neo4jPersistenceContext.class)
class NerOccurrenceDeletePersistenceTest extends AbstractNeo4jTest {

    private static final Metamodel ARCHITECTURE = Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES;
    private static final ArtemisTarget COMPONENT_TARGET = new ArtemisTarget(ARCHITECTURE, NamedEntityType.COMPONENT);
    private static final ArtemisTarget CLASS_TARGET = new ArtemisTarget(Metamodel.CODE_WITH_COMPILATION_UNITS, NamedEntityType.CLASS);

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Autowired
    private Neo4jClient neo4jClient;

    @BeforeEach
    void clearDatabase() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("An occurrence an entity no longer has is deleted; one of another entity and one with a trace link stay")
    void droppedOccurrenceIsDeleted() {
        var current = new NamedArchitectureEntityOccurrence("Gateway", 1);
        var dropped = new NamedArchitectureEntityOccurrence("Gateway", 2);
        var shared = new NamedArchitectureEntityOccurrence("Gateway", 3);
        var linked = new NamedArchitectureEntityOccurrence("Gateway", 4);
        var architectureModel = ArchitectureModelFactory.createArchitectureModel();
        persistenceHandler.saveModel(ARCHITECTURE, architectureModel);
        persistenceHandler.saveNamedArchitectureEntity(entity(current, dropped, shared, linked), COMPONENT_TARGET, false);
        persistenceHandler.saveNamedArchitectureEntity(entity(shared), CLASS_TARGET, false);
        persistenceHandler.saveTraceLinks(List.of(new NamedArchitectureEntityToModelTraceLink(linked, architectureModel.getEndpoints().get(0))));
        Assertions.assertEquals(List.of("Gateway-1", "Gateway-2", "Gateway-3", "Gateway-4"), storedOccurrences());

        persistenceHandler.saveNamedArchitectureEntity(entity(current), COMPONENT_TARGET, false);

        Assertions.assertEquals(List.of("Gateway-1", "Gateway-3", "Gateway-4"), storedOccurrences());
        Assertions.assertEquals(2L, count("MATCH ()-[r:HAS_OCCURRENCE]->() RETURN count(r)"));
        Assertions.assertEquals(1L, count("MATCH (:NamedArchitectureEntityOccurrence {ardocoId: 'Gateway-4'})-[r:TRACES_TO]->() RETURN count(r)"));
    }

    private static NamedArchitectureEntity entity(NamedArchitectureEntityOccurrence... occurrences) {
        return new NamedArchitectureEntity("Gateway", new TreeSet<>(), List.of(occurrences));
    }

    private List<String> storedOccurrences() {
        return List.copyOf(neo4jClient.query("MATCH (o:NamedArchitectureEntityOccurrence) RETURN o.ardocoId ORDER BY o.ardocoId").fetchAs(String.class).all());
    }

    private long count(String query) {
        return neo4jClient.query(query).fetchAs(Long.class).one().orElseThrow();
    }
}
