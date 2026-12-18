/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.codemodel;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.CodeModelNode;

/**
 * Spring Data repository for code model nodes. It deletes one code model by its id, or all code models of a metamodel, together with their items, code
 * files and the inconsistencies of those items.
 */
@Repository
public interface CodeModelRepository extends Neo4jRepository<CodeModelNode, String> {

    /**
     * Deletes the code model with the given id, all of its items and code files, and the inconsistencies attached to those items. Without the last
     * part, a re-saved model would leave orphaned inconsistency nodes behind.
     *
     * @param modelId the id of the code model
     */
    @Query("""
            MATCH (m:CodeModel {modelId: $modelId})
            OPTIONAL MATCH (m)-[:CONTAINS_CODE_ROOT|CONTAINS_CODE_ITEM|HAS_REPOSITORY_ITEM|EXTENDS|IMPLEMENTS|REFERENCES_DATATYPE|HAS_CODE_FILE|FILE_OF*0..]->(n)
            OPTIONAL MATCH (n)-[:HAS_INCONSISTENCY]->(i:Inconsistency)
            DETACH DELETE m, n, i
            """)
    void deleteByModelId(@Param("modelId") String modelId);

    /**
     * Deletes all code models of the given metamodel, their items and code files, and the inconsistencies attached to those items.
     *
     * @param metamodel the metamodel name
     */
    @Query("""
            MATCH (m:CodeModel {metamodel: $mt})
            OPTIONAL MATCH (m)-[:CONTAINS_CODE_ITEM|CONTAINS_CODE_ROOT|HAS_REPOSITORY_ITEM|EXTENDS|IMPLEMENTS|REFERENCES_DATATYPE|HAS_CODE_FILE|FILE_OF*0..]->(child)
            OPTIONAL MATCH (child)-[:HAS_INCONSISTENCY]->(i:Inconsistency)
            DETACH DELETE m, child, i
            """)
    void deleteByMetamodel(@Param("mt") String metamodel);
}
