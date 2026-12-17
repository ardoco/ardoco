/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.ner;

import java.util.List;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.ner.NamedArchitectureEntityNode;

/**
 * Spring Data repository for the nodes of named architecture entities; finds the entities of a metamodel in the linked or the unlinked set.
 */
@Repository
public interface NamedArchitectureEntityRepository extends Neo4jRepository<NamedArchitectureEntityNode, String> {

    List<NamedArchitectureEntityNode> findByMetamodelAndUnlinked(String metamodel, boolean unlinked);
}
