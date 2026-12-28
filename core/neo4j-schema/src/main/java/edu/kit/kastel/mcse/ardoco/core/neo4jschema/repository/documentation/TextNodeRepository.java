/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.documentation;

import java.util.Optional;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.TextNode;

/**
 * Spring Data repository for the text node of the preprocessed documentation. It loads a text with its sentences, words and phrases by its ArDoCo id,
 * checks whether one exists, and deletes one together with them and their text inconsistencies.
 */
@Repository
public interface TextNodeRepository extends Neo4jRepository<TextNode, String> {

    boolean existsByArdocoId(String ardocoId);

    /**
     * Deletes the text with the given ArDoCo id with everything that belongs to it: its sentences, their words, their phrases at any depth and the text
     * inconsistencies attached to them. The trace links of the sentences go with the sentence nodes. Other texts are not touched.
     *
     * @param ardocoId the ArDoCo id of the text
     */
    @Query("""
                MATCH (t:Text {ardocoId: $ardocoId})
                OPTIONAL MATCH (t)-[:HAS_SENTENCE]->(s:Sentence)
                OPTIONAL MATCH (s)-[:HAS_INCONSISTENCY]->(i:TextInconsistency)
                WITH t, s, collect(i) AS inconsistencies
                OPTIONAL MATCH (s)-[:CONTAINS_WORD]->(w:Word)
                WITH t, s, inconsistencies, collect(w) AS words
                OPTIONAL MATCH (s)-[:HAS_ROOT_PHRASE]->(:Phrase)-[:HAS_CHILD_PHRASE*0..]->(p:Phrase)
                WITH t, s, inconsistencies, words, collect(DISTINCT p) AS phrases
                FOREACH (n IN inconsistencies + words + phrases | DETACH DELETE n)
                DETACH DELETE t, s
            """)
    void deleteByArdocoId(@Param("ardocoId") String ardocoId);

    /**
     * Loads a {@link TextNode} together with its related graph (sentences, words, phrases, ...).
     *
     * <p>Uses a derived finder instead of a bare {@code MATCH (t) RETURN t} query on purpose: a custom query returning only the root node does not hydrate the
     * {@code HAS_SENTENCE} (and transitive) relationships, so {@code getSentences()} would come back empty. The derived finder lets Spring Data Neo4j generate
     * the full relationship-hydrating query.
     */
    Optional<TextNode> findByArdocoId(String ardocoId);
}
