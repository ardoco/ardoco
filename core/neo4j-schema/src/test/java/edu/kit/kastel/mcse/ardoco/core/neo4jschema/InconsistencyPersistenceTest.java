/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.PreprocessingData;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.ModelInconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.TextInconsistency;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureComponentNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.TraceableNodeRepository;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.service.ArchitecturePersistenceService;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.service.InconsistencyPersistenceService;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.FakeArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ArchitectureModelFactory;
import edu.kit.kastel.mcse.ardoco.id.types.ModelEntityAbsentFromTextInconsistency;
import edu.kit.kastel.mcse.ardoco.id.types.TextEntityAbsentFromModelInconsistency;

@Deterministic
@SpringBootTest(classes = edu.kit.kastel.mcse.ardoco.core.neo4jschema.Neo4jPersistenceContext.class, properties = "ardoco.persistence.neo4j.enabled=true")
@Import({ Neo4jBridgeActivator.class, Neo4jInitializer.class })
class InconsistencyPersistenceTest extends AbstractNeo4jTest {

    @Autowired
    private InconsistencyPersistenceService persistenceService;

    @Autowired
    private TraceableNodeRepository traceableNodeRepository;

    @Autowired
    private ArchitecturePersistenceService architecturePersistenceService;

    @Autowired
    private Neo4jClient neo4jClient;

    @BeforeEach
    void wipeDatabase() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    void shouldPersistRelationshipAndAvoidNPE() {
        var fakeEntity = new FakeArchitectureEntity("OrderService", "COMP_123", "Component");

        ArchitectureComponentNode archNode = new ArchitectureComponentNode("OrderService", "Component", "COMP_123");
        traceableNodeRepository.save(archNode);

        ModelInconsistency inconsistency = new ModelEntityAbsentFromTextInconsistency(fakeEntity);
        persistenceService.addInconsistencies(List.of(inconsistency));

        var results = persistenceService.getInconsistencies();

        assertFalse(results.isEmpty(), "Should have retrieved an inconsistency");
        Inconsistency retrieved = results.stream()
                .filter(ModelEntityAbsentFromTextInconsistency.class::isInstance)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Retrieved inconsistency should be a ModelInconsistency"));
        ModelEntityAbsentFromTextInconsistency entity = (ModelEntityAbsentFromTextInconsistency) retrieved;

        assertEquals("COMP_123", entity.getModelInstanceUid());
        assertTrue(retrieved.getReason().contains("OrderService"));
    }

    @Test
    void shouldPersistTextInconsistencyAndRetrieveCorrectly() {
        int sentenceNum = 5;
        String sentenceText = "The system shall provide a Login component.";
        neo4jClient.query(
                "CREATE (:Text {ardocoId: $textId})-[:HAS_SENTENCE]->(:Sentence:Traceable {ardocoId: 'inconsistency-test-sentence', " + "sentenceNumber: $sentenceIndex, text: $text})")
                .bindAll(Map.of("textId", PreprocessingData.ID, "sentenceIndex", sentenceNum - 1, "text", sentenceText))
                .run();

        String name = "inconsistency";
        double confidence = 0.85;
        TextInconsistency textInconsistency = new TextEntityAbsentFromModelInconsistency(name, sentenceNum, confidence, null);

        persistenceService.addInconsistencies(List.of(textInconsistency));
        var results = persistenceService.getInconsistencies();

        assertFalse(results.isEmpty(), "Should have retrieved an inconsistency");

        TextInconsistency retrieved = results.stream().filter(TextInconsistency.class::isInstance).map(TextInconsistency.class::cast).findFirst().orElseThrow();

        assertEquals(sentenceNum, retrieved.getSentenceNumber());
        assertTrue(retrieved.getReason().contains(name));
        assertTrue(retrieved.getReason().contains("0.85"));
        assertEquals("TextEntityAbsentFromModel", retrieved.getType());
    }

    @Test
    void resavingAModelRemovesItsInconsistenciesInsteadOfLeavingOrphans() {
        var model = ArchitectureModelFactory.createArchitectureModel();
        architecturePersistenceService.saveArchitectureModel(model);

        var authService = new FakeArchitectureEntity("AuthService", "id_comp_auth", "Component");
        persistenceService.addInconsistencies(List.of(new ModelEntityAbsentFromTextInconsistency(authService)));
        assertTrue(hasInconsistencyFor("id_comp_auth"), "Precondition: the inconsistency is attached to the model item");

        // Saving the same model again replaces its items; the attached inconsistency must go with them.
        architecturePersistenceService.saveArchitectureModel(model);

        assertEquals(0L, countOrphanedModelInconsistencies(), "No model inconsistency may be left without its model element");
        var results = assertDoesNotThrow(() -> persistenceService.getInconsistencies());
        assertTrue(results.stream().noneMatch(i -> i instanceof ModelEntityAbsentFromTextInconsistency m && "id_comp_auth".equals(m.getModelInstanceUid())));
    }

    private boolean hasInconsistencyFor(String ardocoId) {
        return neo4jClient.query("MATCH (:Traceable {ardocoId: $id})-[:HAS_INCONSISTENCY]->(i:ModelInconsistency) RETURN count(i) > 0 AS found")
                .bind(ardocoId)
                .to("id")
                .fetchAs(Boolean.class)
                .one()
                .orElse(false);
    }

    private long countOrphanedModelInconsistencies() {
        return neo4jClient.query("MATCH (i:ModelInconsistency) WHERE NOT ()-[:HAS_INCONSISTENCY]->(i) RETURN count(i) AS c")
                .fetchAs(Long.class)
                .one()
                .orElse(0L);
    }
}
