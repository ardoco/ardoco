/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository;

import java.util.Optional;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

/**
 * Spring Data repository for traceable nodes, the nodes that can be the end of a trace link; finds one by its ArDoCo id.
 */
@Repository
public interface TraceableNodeRepository extends Neo4jRepository<TraceableNode, String> {

    Optional<TraceableNode> findByArdocoId(String ardocoId);

}
