/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code TextInconsistency} for an inconsistency found in a sentence of the documentation. It keeps the sentence number, the
 * confidence and the name the inconsistency is about.
 */
@Node("TextInconsistency")
public class TextInconsistencyNode extends InconsistencyNode {
    private int sentenceNumber;

    private double confidence;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String name;

    @Override
    public <T> T accept(InconsistencyNodeVisitor<T> visitor) {
        return visitor.visit(this);
    }

    public int getSentenceNumber() {
        return sentenceNumber;
    }

    public double getConfidence() {
        return confidence;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
