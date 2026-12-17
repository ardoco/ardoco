/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.tracelink;

import java.util.List;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceLinkType;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

/**
 * Spring Data repository for trace links: loads the traceable nodes with their {@code TRACES_TO} relationships of one trace-link kind, and deletes all
 * relationships of one kind.
 */
@Repository
public interface TraceLinkRepository extends Neo4jRepository<TraceableNode, String> {

    /**
     * Finds all TraceableNodes that have a relationship of a specific TraceLinkType. This query traverses the 'TRACES_TO' relationship and filters by the
     * property.
     */
    @Query("""
            MATCH (source:Traceable)-[r:TRACES_TO]->(target:Traceable)
            WHERE r.traceLinkType = $type
            RETURN source, collect(r), collect(target)
            """)
    List<TraceableNode> findAllByRelationshipType(@Param("type") TraceLinkType type);

    @Query("MATCH ()-[r:TRACES_TO]->() WHERE r.traceLinkType = $type DELETE r")
    void deleteLinksByType(@Param("type") TraceLinkType type);
}
