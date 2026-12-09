/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.repository.documentation;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import io.github.ardoco.core.neo4jschema.entities.documentation.WordNode;

/**
 * Spring Data repository for the Word nodes of the documentation graph (created during text preprocessing).
 */
@Repository
public interface DocumentationGraphRepository extends Neo4jRepository<WordNode, String> {
}
