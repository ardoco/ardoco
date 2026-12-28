/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies.ArchitectureType;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

/**
 * Graph node with the label {@code Sentence} for a sentence of the documentation text. It keeps the sentence number and text and links to the next sentence
 * ({@code NEXT_SENTENCE}), to its words ({@code CONTAINS_WORD}) and to its root phrases ({@code HAS_ROOT_PHRASE}); as a traceable node it can be the end of
 * a trace link and carry inconsistencies.
 */
@Node("Sentence")
public class SentenceNode extends TraceableNode {

    private int sentenceNumber;
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String text;

    @Relationship(type = "NEXT_SENTENCE", direction = Relationship.Direction.OUTGOING)
    private @Nullable SentenceNode nextSentence;

    // Words contained in this sentence
    @Relationship(type = "CONTAINS_WORD", direction = Relationship.Direction.OUTGOING)
    private List<WordNode> words = new ArrayList<>();

    @Relationship(type = "HAS_ROOT_PHRASE", direction = Relationship.Direction.OUTGOING)
    private List<PhraseNode> rootPhrases = new ArrayList<>();

    public SentenceNode(int sentenceNumber, String text) {
        super(idOf(sentenceNumber, text));
        this.sentenceNumber = sentenceNumber;
        this.text = text;
    }

    public SentenceNode() {
    }

    /**
     * Returns the {@code ardocoId} of the node of a sentence: the sentence number and the hash code of the text, separated by a colon, so that the digits
     * of the two cannot run into each other. Everything that looks up a sentence node by its id must use this method.
     *
     * @param sentenceNumber the number of the sentence in the text
     * @param text           the text of the sentence
     * @return the id of the sentence node
     */
    public static String idOf(int sentenceNumber, String text) {
        return sentenceNumber + ":" + text.hashCode();
    }

    @Override
    public ArchitectureType getModelType() {
        return ArchitectureType.DOCUMENTATION;
    }

    public void setNextSentence(@Nullable SentenceNode nextSentence) {
        this.nextSentence = nextSentence;
    }

    public List<WordNode> getWords() {
        return words;
    }

    public List<PhraseNode> getRootPhrases() {
        return rootPhrases;
    }

    public void setText(String text) {
        this.text = text;
    }

    public void setWords(List<WordNode> words) {
        this.words = words;
    }

    public void setRootPhrases(List<PhraseNode> rootPhrases) {
        this.rootPhrases = rootPhrases;
    }

    public String getId() {
        return ardocoId;
    }

    public int getSentenceNumber() {
        return sentenceNumber;
    }

    public String getText() {
        return text;
    }

    public @Nullable SentenceNode getNextSentence() {
        return nextSentence;
    }
}
