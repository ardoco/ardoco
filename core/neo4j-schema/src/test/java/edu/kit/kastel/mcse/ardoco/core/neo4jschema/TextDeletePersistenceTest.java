/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.List;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.PreprocessingData;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.SentenceModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jPhrase;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jSentence;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jText;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jWord;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ArchitectureModelFactory;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.CodeModelFactory;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.TextFactory;
import edu.kit.kastel.mcse.ardoco.id.types.TextEntityAbsentFromModelInconsistency;

/**
 * Deleting a preprocessed text, directly or by saving it again, removes everything that belongs to this text (its phrases at any depth, the trace links
 * and the inconsistencies of its sentences) and nothing that belongs to another text.
 */
@SpringBootTest(classes = Neo4jPersistenceContext.class)
class TextDeletePersistenceTest extends AbstractNeo4jTest {

    private static final String OTHER_TEXT = "other_text";

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Autowired
    private Neo4jClient neo4jClient;

    @BeforeEach
    void clearDatabase() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("Saving a text again whose phrases only know their direct children leaves no phrase of the first save, also not below the third level")
    void savingAgainLeavesNoDeepPhrase() {
        Text text = createTextWithNestedPhrases();
        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);
        Assertions.assertEquals(5L, count("MATCH (p:Phrase) RETURN count(p)"));
        Assertions.assertEquals(4L, count("MATCH ()-[r:HAS_CHILD_PHRASE]->() RETURN count(r)"));

        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);

        Assertions.assertEquals(5L, count("MATCH (p:Phrase) RETURN count(p)"));
        Assertions.assertEquals(4L, count("MATCH ()-[r:HAS_CHILD_PHRASE]->() RETURN count(r)"));
        Assertions.assertEquals(1L, count("MATCH (w:Word) RETURN count(w)"));
    }

    @Test
    @DisplayName("Saving a text again removes the inconsistencies of its former sentences")
    void savingAgainLeavesNoInconsistencyWithoutSentence() {
        Text text = TextFactory.createComplexText();
        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);
        persistenceHandler.addInconsistencies(List.of(new TextEntityAbsentFromModelInconsistency("Missing", 1, 1.0, null)));
        Assertions.assertEquals(1L, count("MATCH (i:TextInconsistency) RETURN count(i)"));

        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);

        Assertions.assertEquals(0L, count("MATCH (i:TextInconsistency) RETURN count(i)"));
    }

    @Test
    @DisplayName("Deleting one of two texts keeps the sentences, trace links and inconsistencies of the other")
    void deletingATextKeepsTheOther() {
        Text kept = TextFactory.createComplexText();
        Text deleted = createTextWithNestedPhrases();
        var architectureModel = ArchitectureModelFactory.createArchitectureModel();
        var codeModel = CodeModelFactory.createCodeModel();
        persistenceHandler.savePreprocessedText(kept, PreprocessingData.ID);
        persistenceHandler.savePreprocessedText(deleted, OTHER_TEXT);
        persistenceHandler.saveModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES, architectureModel);
        persistenceHandler.saveModel(Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES, codeModel);
        var architectureItem = architectureModel.getEndpoints().get(0);
        var codeItem = codeModel.getEndpoints().get(0);
        var keptSentence = kept.getSentences().get(0);
        var deletedSentence = deleted.getSentences().get(0);
        persistenceHandler.saveTraceLinks(List.of(new SentenceModelTraceLink(keptSentence, architectureItem), new SentenceModelTraceLink(keptSentence,
                codeItem), new SentenceModelTraceLink(deletedSentence, architectureItem), new SentenceModelTraceLink(deletedSentence, codeItem)));
        persistenceHandler.addInconsistencies(List.of(new TextEntityAbsentFromModelInconsistency("Missing", 1, 1.0, null)));
        neo4jClient.query("""
                MATCH (:Text {ardocoId: $id})-[:HAS_SENTENCE]->(s:Sentence)
                CREATE (s)-[:HAS_INCONSISTENCY]->(:TextInconsistency:Inconsistency {id: 'other', reason: 'other'})
                """).bind(OTHER_TEXT).to("id").run();
        Assertions.assertEquals(4L, count("MATCH (:Sentence)-[r:TRACES_TO]->() RETURN count(r)"));
        Assertions.assertEquals(2L, count("MATCH (:Sentence)-[:HAS_INCONSISTENCY]->(i:TextInconsistency) RETURN count(i)"));

        persistenceHandler.deletePreprocessedText(OTHER_TEXT);

        Assertions.assertFalse(persistenceHandler.hasPreprocessedText(OTHER_TEXT));
        Assertions.assertTrue(persistenceHandler.hasPreprocessedText(PreprocessingData.ID));
        Assertions.assertEquals(2L, count("MATCH (:Sentence {sentenceNumber: 0})-[r:TRACES_TO]->() RETURN count(r)"));
        Assertions.assertEquals(2L, count("MATCH ()-[r:TRACES_TO]->() RETURN count(r)"));
        Assertions.assertEquals(1L, count("MATCH (:Sentence {sentenceNumber: 0})-[:HAS_INCONSISTENCY]->(i:TextInconsistency) RETURN count(i)"));
        Assertions.assertEquals(1L, count("MATCH (i:TextInconsistency) RETURN count(i)"));
        Assertions.assertEquals(2L, count("MATCH (s:Sentence) RETURN count(s)"));
        Assertions.assertEquals(9L, count("MATCH (w:Word) RETURN count(w)"));
        Assertions.assertEquals(2L, count("MATCH (p:Phrase) RETURN count(p)"));
    }

    private long count(String query) {
        return neo4jClient.query(query).fetchAs(Long.class).one().orElseThrow();
    }

    /**
     * Creates a text of one sentence, whose number and word position do not occur in {@link TextFactory#createComplexText()}. The sentence has one top
     * phrase with a chain of four phrases below it, and each phrase returns only its direct child as subphrase.
     */
    private static Text createTextWithNestedPhrases() {
        Neo4jSentence sentence = new TopPhraseSentence(2, "Stop.");
        Neo4jWord word = new Neo4jWord(9, "Stop", "stop", "VB", sentence);
        Phrase phrase = new DirectChildrenPhrase("level 4", sentence, word, List.of());
        for (int level = 3; level >= 0; level--) {
            phrase = new DirectChildrenPhrase("level " + level, sentence, word, List.of(phrase));
        }
        sentence.setWords(List.of(word));
        sentence.setPhrases(List.of(phrase));
        return new Neo4jText(List.of(sentence));
    }

    private static final class TopPhraseSentence extends Neo4jSentence {

        private TopPhraseSentence(int sentenceNumber, String text) {
            super(sentenceNumber, text);
        }

        @Override
        public ImmutableList<Phrase> getPhrases() {
            return Lists.immutable.with(super.getPhrases().getFirst());
        }
    }

    private static final class DirectChildrenPhrase extends Neo4jPhrase {

        private final List<Phrase> children;

        private DirectChildrenPhrase(String text, Neo4jSentence sentence, Neo4jWord word, List<Phrase> children) {
            super(text, "VP", sentence, List.of(word), children);
            this.children = children;
        }

        @Override
        public ImmutableList<Phrase> getSubphrases() {
            return Lists.immutable.withAll(children);
        }
    }
}
