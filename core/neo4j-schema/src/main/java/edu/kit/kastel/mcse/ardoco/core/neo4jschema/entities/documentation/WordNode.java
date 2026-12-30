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
 * Graph node with the label {@code Word} for a word of the preprocessed text. It keeps the position, text, lemma and part-of-speech tag and links to the
 * next word ({@code NEXT_WORD}) and to the words it depends on ({@code DEPENDENCY}, with the dependency type).
 */
@Node("Word")
public class WordNode {

    @Id
    @GeneratedValue(generatorClass = UUIDStringGenerator.class)
    private @Nullable String id;

    private int position;
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String text;
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String lemma;
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String posTag;

    @Relationship(type = "NEXT_WORD", direction = Relationship.Direction.OUTGOING)
    private @Nullable WordNode nextWord;

    @Relationship(type = "DEPENDENCY", direction = Relationship.Direction.OUTGOING)
    private List<DependencyRelationship> dependencies = new ArrayList<>();

    public WordNode(int position, String text, String lemma, String posTag) {
        this.position = position;
        this.text = text;
        this.lemma = lemma;
        this.posTag = posTag;
    }

    public WordNode() {
    }

    public void addDependency(String type, WordNode target, int outgoingIndex, int incomingIndex) {
        this.dependencies.add(new DependencyRelationship(type, target, outgoingIndex, incomingIndex));
    }

    public void setNextWord(@Nullable WordNode nextWord) {
        this.nextWord = nextWord;
    }

    public @Nullable String getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getText() {
        return text;
    }

    public String getLemma() {
        return lemma;
    }

    public String getPosTag() {
        return posTag;
    }

    public @Nullable WordNode getNextWord() {
        return nextWord;
    }

    public List<DependencyRelationship> getDependencies() {
        return dependencies;
    }
}
