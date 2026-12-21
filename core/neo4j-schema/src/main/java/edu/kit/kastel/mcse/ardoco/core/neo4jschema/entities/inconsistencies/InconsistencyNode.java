/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies;

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

/**
 * Base class of the graph nodes for inconsistencies, with the label {@code Inconsistency}. It keeps the reason and the type; the traceable node the
 * inconsistency belongs to links to it with {@code HAS_INCONSISTENCY}.
 */
@Node("Inconsistency")
public abstract class InconsistencyNode {

    @Id
    @GeneratedValue(generatorClass = UUIDStringGenerator.class)
    private @Nullable String id;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    protected String reason;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    protected String type;

    @Relationship(type = "HAS_INCONSISTENCY", direction = Relationship.Direction.INCOMING)
    protected @Nullable TraceableNode traceableNode;

    protected InconsistencyNode() {
    }

    public abstract <T> T accept(InconsistencyNodeVisitor<T> visitor);

    public @Nullable TraceableNode getTraceableNode() {
        return traceableNode;
    }

    public @Nullable String getId() {
        return id;
    }

    public String getReason() {
        return reason;
    }

    public String getType() {
        return type;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        InconsistencyNode that = (InconsistencyNode) o;
        return Objects.equals(reason, that.reason) && Objects.equals(type, that.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reason, type);
    }
}
