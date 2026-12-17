/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository;

import java.util.Optional;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

@Repository
public interface TraceableNodeRepository extends Neo4jRepository<TraceableNode, String> {

    Optional<TraceableNode> findByArdocoId(String ardocoId);

}
