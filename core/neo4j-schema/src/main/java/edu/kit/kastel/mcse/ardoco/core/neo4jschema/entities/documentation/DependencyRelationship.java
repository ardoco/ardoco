/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

/**
 * Represents a relationship between two Word Nodes. The parser lists the dependent words of one type in its own order, which the word positions do
 * not give, so the relationship keeps the place of its target among the source word's outgoing words of that type ({@code outgoingIndex}) and the
 * place of its source among the target word's incoming words of that type ({@code incomingIndex}); -1 means unknown.
 */
@RelationshipProperties
public class DependencyRelationship {

    @Id
    @GeneratedValue
    private @Nullable String id;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the relationship
    private String dependencyType; // Stores DependencyTag.name()

    @TargetNode
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the relationship
    private WordNode targetWord;

    private int outgoingIndex = -1;

    private int incomingIndex = -1;

    public DependencyRelationship(String dependencyType, WordNode targetWord, int outgoingIndex, int incomingIndex) {
        this.dependencyType = dependencyType;
        this.targetWord = targetWord;
        this.outgoingIndex = outgoingIndex;
        this.incomingIndex = incomingIndex;
    }

    public DependencyRelationship() {
    }

    public String getDependencyType() {
        return dependencyType;
    }

    public int getOutgoingIndex() {
        return outgoingIndex;
    }

    public int getIncomingIndex() {
        return incomingIndex;
    }

    public WordNode getTargetWord() {
        return targetWord;
    }
}
