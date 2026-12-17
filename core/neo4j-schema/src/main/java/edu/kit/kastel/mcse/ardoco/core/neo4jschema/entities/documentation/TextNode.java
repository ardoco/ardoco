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
 * Graph node with the label {@code Text} for the preprocessed documentation text of a run. It keeps the text's id and links to its sentences with
 * {@code HAS_SENTENCE}.
 */
@Node("Text")
public class TextNode {

    @Id
    @GeneratedValue(generatorClass = UUIDStringGenerator.class)
    private @Nullable String id;

    @Relationship(type = "HAS_SENTENCE", direction = Relationship.Direction.OUTGOING)
    private List<SentenceNode> sentences = new ArrayList<>();

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String ardocoId;

    public TextNode(String ardocoId) {
        this.ardocoId = ardocoId;
    }

    public TextNode() {
    }

    public void addSentence(SentenceNode sentence) {
        this.sentences.add(sentence);
    }

    public @Nullable String getId() {
        return id;
    }

    public String getArdocoId() {
        return ardocoId;
    }

    public List<SentenceNode> getSentences() {
        return sentences;
    }

    public void setSentences(List<SentenceNode> sentences) {
        this.sentences = sentences;
    }
}
