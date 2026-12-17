/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.codemodel;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.CodeItemNode;

/**
 * Spring Data repository for code item nodes, with the standard operations only.
 */
@Repository
public interface CodeItemRepository extends Neo4jRepository<CodeItemNode, String> {
}
