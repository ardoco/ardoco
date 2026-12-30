/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.RelationshipProperties;
import org.springframework.data.neo4j.core.schema.TargetNode;

/**
 * A trace link stored as a {@code TRACES_TO} relationship from one traceable node to another. It keeps the kind of the link and its optional confidence.
 */
@RelationshipProperties
public class TraceLinkRelationship {

    @Id
    @GeneratedValue
    protected @Nullable String id;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the relationship
    private TraceLinkType traceLinkType;
    private @Nullable Double confidence;

    @TargetNode
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the relationship
    private TraceableNode targetNode;

    public TraceableNode getTargetNode() {
        return this.targetNode;
    }

    public @Nullable Double getConfidence() {
        return confidence;
    }

    public TraceLinkType getTraceLinkType() {
        return traceLinkType;
    }
}
