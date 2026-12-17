/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

/**
 * Graph node with the label {@code Phrase} for a phrase of a sentence of the preprocessed text. It keeps the phrase text and type and links to its child
 * phrases ({@code HAS_CHILD_PHRASE}) and to the words it contains ({@code CONTAINS_WORD}).
 */
@Node("Phrase")
public class PhraseNode {

    @Id
    @GeneratedValue(generatorClass = UUIDStringGenerator.class)
    private @Nullable String id;

    public PhraseNode() {
    }

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String text;
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String phraseType; // e.g., NP, VP

    @Relationship(type = "HAS_CHILD_PHRASE", direction = Relationship.Direction.OUTGOING)
    private List<PhraseNode> childPhrases = new ArrayList<>();

    @Relationship(type = "CONTAINS_WORD", direction = Relationship.Direction.OUTGOING)
    private List<WordNode> containedWords = new ArrayList<>();

    public PhraseNode(String text, String phraseType) {
        this.text = text;
        this.phraseType = phraseType;
    }

    public void addChildPhrase(PhraseNode phrase) {
        this.childPhrases.add(phrase);
    }

    public void addContainedWord(WordNode word) {
        this.containedWords.add(word);
    }

    public @Nullable String getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public String getPhraseType() {
        return phraseType;
    }

    public List<PhraseNode> getChildPhrases() {
        return childPhrases;
    }

    public List<WordNode> getContainedWords() {
        return containedWords;
    }
}
