/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies;

import java.util.Objects;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code ModelInconsistency} for an inconsistency of an architecture or code model item. It keeps the id of that item.
 */
@Node("ModelInconsistency")
public class ModelInconsistencyNode extends InconsistencyNode {

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String modelArdocoId;

    @Override
    public <T> T accept(InconsistencyNodeVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        if (!super.equals(o)) {
            return false;
        }
        ModelInconsistencyNode that = (ModelInconsistencyNode) o;
        return Objects.equals(modelArdocoId, that.modelArdocoId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), modelArdocoId);
    }
}
