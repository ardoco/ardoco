/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies.ArchitectureType;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

/**
 * Base class of the graph nodes for the items of an architecture model (components, interfaces and methods), with the label {@code ArchitectureItem}. It
 * keeps the item's name; as a traceable node it can be the end of a trace link and carry inconsistencies.
 */
@Node("ArchitectureItem")
public abstract class ArchitectureItemNode extends TraceableNode implements Comparable<ArchitectureItemNode> {

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    protected String name;

    protected ArchitectureItemNode(String name, String ardocoId) {
        super(ardocoId);
        this.name = name;
    }

    protected ArchitectureItemNode() {
    }

    public String getName() {
        return name;
    }

    @Override
    public String getArdocoId() {
        return ardocoId;
    }

    @Override
    public ArchitectureType getModelType() {
        return ArchitectureType.ARCHITECTURE;
    }

    /**
     * Orders architecture nodes by their id, and nodes of different classes with the same id by class name. The id is the database id, set by every
     * constructor and by Spring Data when it loads the node, so comparing by it alone keeps equals, hashCode and compareTo consistent with each other, which
     * the earlier fallback to the name could not.
     */
    @Override
    public int compareTo(ArchitectureItemNode other) {
        int byId = ardocoId.compareTo(other.ardocoId);
        if (byId != 0) {
            return byId;
        }
        return getClass().getName().compareTo(other.getClass().getName());
    }

    /**
     * Two architecture nodes are equal if they have the same class and the same id, which matches {@link #compareTo(ArchitectureItemNode)}.
     */
    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return ardocoId.equals(((ArchitectureItemNode) other).ardocoId);
    }

    /**
     * Derived from the id only, as {@link #equals(Object)} is.
     */
    @Override
    public int hashCode() {
        return ardocoId.hashCode();
    }
}
