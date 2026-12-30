/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.documentation;

import java.util.Optional;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SimpleTextNode;

/**
 * Spring Data repository for simple text nodes. It finds a simple text by its identifier, checks whether one exists, and deletes one together with its
 * sentences.
 */
@Repository
public interface SimpleTextRepository extends Neo4jRepository<SimpleTextNode, String> {

    Optional<SimpleTextNode> findByIdentifier(String identifier);

    boolean existsByIdentifier(String identifier);

    @Query("""
            MATCH (s:SimpleText {identifier: $id})
            OPTIONAL MATCH (s)-[:HAS_SENTENCE]->(sentence:Sentence)
            DETACH DELETE s, sentence
            """)
    void deleteByIdentifier(@Param("id") String id);
}
