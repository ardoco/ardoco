/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink;

import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.data.annotation.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies.ArchitectureType;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies.InconsistencyNode;

/**
 * Base class of the graph nodes that can be the source or target of a trace link, with the label {@code Traceable} and keyed by their ArDoCo id. They link
 * to their trace links with {@code TRACES_TO} and to their inconsistencies with {@code HAS_INCONSISTENCY}.
 */
@Deterministic
@Node("Traceable")
public abstract class TraceableNode {

    @Id
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    protected String ardocoId;

    @Relationship(type = "TRACES_TO", direction = Relationship.Direction.OUTGOING)
    protected Set<TraceLinkRelationship> outgoingLinks = new LinkedHashSet<>();

    @Relationship(type = "HAS_INCONSISTENCY", direction = Relationship.Direction.OUTGOING)
    protected Set<InconsistencyNode> inconsistencies = new LinkedHashSet<>();

    protected TraceableNode() {
    }

    protected TraceableNode(String ardocoId) {
        this.ardocoId = ardocoId;
    }

    public Set<TraceLinkRelationship> getOutgoingLinks() {
        return outgoingLinks;
    }

    public Set<InconsistencyNode> getInconsistencies() {
        return inconsistencies;
    }

    public void addInconsistency(InconsistencyNode inconsistency) {
        this.inconsistencies.add(inconsistency);
    }

    public abstract ArchitectureType getModelType();

    public String getArdocoId() {
        return ardocoId;
    }

}
