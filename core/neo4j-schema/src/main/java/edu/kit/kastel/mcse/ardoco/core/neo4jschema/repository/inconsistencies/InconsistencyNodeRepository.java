/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.inconsistencies;

import java.util.List;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies.InconsistencyNode;

/**
 * Spring Data repository for inconsistency nodes. It loads all inconsistencies with the traceable nodes they belong to, and deletes the inconsistencies of
 * architecture items, of code items, or all text inconsistencies.
 */
@Repository
public interface InconsistencyNodeRepository extends Neo4jRepository<InconsistencyNode, String> {

    @Query("""
                MATCH (i:Inconsistency)
                OPTIONAL MATCH (t:Traceable)-[r:HAS_INCONSISTENCY]->(i)
                RETURN i, collect(r), collect(t)
            """)
    List<InconsistencyNode> findAllWithRelationships();

    @Query("MATCH (i:Inconsistency)<-[:HAS_INCONSISTENCY]-(:ArchitectureItem) DETACH DELETE i")
    void deleteInconsistenciesForArchitectureItems();

    @Query("MATCH (i:Inconsistency)<-[:HAS_INCONSISTENCY]-(:CodeItem) DETACH DELETE i")
    void deleteInconsistenciesForCodeItems();

    @Query("MATCH (n:TextInconsistency) DETACH DELETE n")
    void deleteTextInconsistencies();

}
