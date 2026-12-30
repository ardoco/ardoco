/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import edu.kit.kastel.mcse.ardoco.core.api.PreprocessingData;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.service.MissingLinkTargetException;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.FakeArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ArchitectureModelFactory;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.TextFactory;
import edu.kit.kastel.mcse.ardoco.id.types.ModelEntityAbsentFromTextInconsistency;
import edu.kit.kastel.mcse.ardoco.id.types.TextEntityAbsentFromModelInconsistency;

@Deterministic
@SpringBootTest(classes = Neo4jPersistenceContext.class)
class InconsistencyWritePathTest extends AbstractNeo4jTest {

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Autowired
    private Neo4jClient neo4jClient;

    private Text text;

    @BeforeEach
    void setUp() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
        text = TextFactory.createComplexText();
        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);
    }

    @AfterEach
    void tearDown() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("A 1-based text inconsistency on the last sentence is attached to that sentence (0-based n-1) and keeps its 1-based number")
    void lastSentenceInconsistencyAttachesToItsSentence() {
        int lastSentenceOneBased = text.getSentences().size();

        persistenceHandler.addInconsistencies(List.of(new TextEntityAbsentFromModelInconsistency("database", lastSentenceOneBased, 0.9, null)));

        List<Map<String, Object>> edges = neo4jClient.query("""
                MATCH (:Text {ardocoId: $textId})-[:HAS_SENTENCE]->(s:Sentence)-[:HAS_INCONSISTENCY]->(i:TextInconsistency)
                RETURN s.sentenceNumber AS sentence, i.sentenceNumber AS inconsistency
                """).bind(PreprocessingData.ID).to("textId").fetch().all().stream().toList();
        Assertions.assertEquals(1, edges.size(), edges.toString());
        Assertions.assertEquals(lastSentenceOneBased - 1, ((Number) edges.getFirst().get("sentence")).intValue());
        Assertions.assertEquals(lastSentenceOneBased, ((Number) edges.getFirst().get("inconsistency")).intValue());
    }

    @Test
    @DisplayName("Saving queued inconsistencies loads no entity and needs at most one query per inconsistency kind")
    void savingInconsistenciesLoadsNoEntities() {
        ArchitectureModel architectureModel = ArchitectureModelFactory.createArchitectureModel();
        persistenceHandler.saveModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES, architectureModel);
        List<Inconsistency> inconsistencies = List.of(new TextEntityAbsentFromModelInconsistency("login", 1, 0.9, null),
                new TextEntityAbsentFromModelInconsistency("component", 1, 0.8, null), new TextEntityAbsentFromModelInconsistency("database", 2, 0.7, null),
                new ModelEntityAbsentFromTextInconsistency(architectureModel.getEndpoints().get(0)), new ModelEntityAbsentFromTextInconsistency(
                        architectureModel.getEndpoints().get(1)));

        List<String> statements = LogCapture.cypherStatements(() -> persistenceHandler.addInconsistencies(inconsistencies));

        Assertions.assertFalse(statements.isEmpty(), "the Cypher statement log must be captured");
        Assertions.assertTrue(statements.stream().noneMatch(statement -> statement.contains("RETURN n{")), statements.toString());
        Assertions.assertTrue(statements.size() <= 2, statements.size() + " statements: " + statements);
        Assertions.assertEquals(5L, neo4jClient.query("MATCH ()-[r:HAS_INCONSISTENCY]->() RETURN count(r) AS c").fetchAs(Long.class).one().orElse(0L));
    }

    @Test
    @DisplayName("Two text inconsistencies that differ only in a confidence below the rounding of their reason stay two nodes with their exact confidences")
    void textInconsistenciesWithSameRoundedConfidenceStaySeparate() {
        var first = new TextEntityAbsentFromModelInconsistency("database", 1, 0.7512, null);
        var second = new TextEntityAbsentFromModelInconsistency("database", 1, 0.7488, null);
        Assertions.assertEquals(first.getReason(), second.getReason());

        persistenceHandler.addInconsistencies(List.of(first, second));

        List<Double> confidences = neo4jClient.query("""
                MATCH (:Sentence {sentenceNumber: 0})-[:HAS_INCONSISTENCY]->(i:TextInconsistency)
                RETURN i.confidence AS confidence ORDER BY confidence
                """).fetchAs(Double.class).all().stream().toList();
        Assertions.assertEquals(List.of(0.7488, 0.7512), confidences);
        Assertions.assertEquals(2L, neo4jClient.query("MATCH (i:TextInconsistency) RETURN count(i) AS c").fetchAs(Long.class).one().orElse(0L));
    }

    @Test
    @DisplayName("The same text inconsistency saved in one call and again in a second call stays one node")
    void sameTextInconsistencyStaysOneNode() {
        var inconsistency = new TextEntityAbsentFromModelInconsistency("database", 1, 0.7512, null);

        persistenceHandler.addInconsistencies(List.of(inconsistency, new TextEntityAbsentFromModelInconsistency("database", 1, 0.7512, null)));
        persistenceHandler.addInconsistencies(List.of(inconsistency));

        Assertions.assertEquals(1L, neo4jClient.query("MATCH (i:TextInconsistency) RETURN count(i) AS c").fetchAs(Long.class).one().orElse(0L));
        Assertions.assertEquals(1L, neo4jClient.query("MATCH ()-[r:HAS_INCONSISTENCY]->(:TextInconsistency) RETURN count(r) AS c")
                .fetchAs(Long.class)
                .one()
                .orElse(0L));
    }

    @Test
    @DisplayName("A model inconsistency without its model element fails with one ERROR naming the kind and the id")
    void modelInconsistencyWithoutParentFails() {
        var ghost = new ModelEntityAbsentFromTextInconsistency(new FakeArchitectureEntity("Ghost", "ghost-model-id", "Component"));
        var ghosts = List.of(ghost);

        List<ILoggingEvent> events = captureErrors(() -> Assertions.assertThrows(MissingLinkTargetException.class, () -> persistenceHandler.addInconsistencies(
                ghosts)));

        List<String> errors = errorMessages(events);
        Assertions.assertEquals(1, errors.size(), errors.toString());
        Assertions.assertTrue(errors.getFirst().contains("Inconsistency"), errors.getFirst());
        Assertions.assertTrue(errors.getFirst().contains("ghost-model-id"), errors.getFirst());
    }

    @Test
    @DisplayName("A text inconsistency whose sentence does not exist fails with one ERROR naming the kind and the sentence")
    void textInconsistencyWithoutSentenceFails() {
        var ghost = new TextEntityAbsentFromModelInconsistency("ghost", 99, 0.5, null);
        var ghosts = List.of(ghost);

        List<ILoggingEvent> events = captureErrors(() -> Assertions.assertThrows(MissingLinkTargetException.class, () -> persistenceHandler.addInconsistencies(
                ghosts)));

        List<String> errors = errorMessages(events);
        Assertions.assertEquals(1, errors.size(), errors.toString());
        Assertions.assertTrue(errors.getFirst().contains("Inconsistency"), errors.getFirst());
        Assertions.assertTrue(errors.getFirst().contains("99"), errors.getFirst());
    }

    private static List<ILoggingEvent> captureErrors(Runnable action) {
        return LogCapture.events("edu.kit.kastel.mcse.ardoco.core.neo4jschema", action);
    }

    private static List<String> errorMessages(List<ILoggingEvent> events) {
        return events.stream().filter(event -> event.getLevel() == Level.ERROR).map(ILoggingEvent::getFormattedMessage).toList();
    }
}
