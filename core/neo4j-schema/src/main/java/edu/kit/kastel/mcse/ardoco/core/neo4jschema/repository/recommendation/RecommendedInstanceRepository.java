/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.recommendation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.recommendation.RecommendedInstanceNode;

/**
 * Repository for {@link RecommendedInstanceNode}s.
 * <p>
 * Writes go through {@link #saveWithMappings} instead of {@code save(RecommendedInstanceNode)}. A {@code save} needs fully
 * loaded NounMapping nodes and then cascades through their (cyclic) Word/Phrase subgraphs. The queries below only write the RecommendedInstance node
 * and its own outgoing edges; NounMapping nodes are matched by their indexed {@code ardocoId}, never loaded or written.
 */
@Deterministic
@Repository
public interface RecommendedInstanceRepository extends Neo4jRepository<RecommendedInstanceNode, String> {

    Optional<RecommendedInstanceNode> findByArdocoId(String ardocoId);

    @Query("MATCH (ri:RecommendedInstance {ardocoId: $ardocoId}) DETACH DELETE ri")
    void deleteByArdocoId(@Param("ardocoId") String ardocoId);

    /**
     * Creates or updates the RecommendedInstance node and replaces its outgoing HAS_NAME_MAPPING and HAS_TYPE_MAPPING edges in one round trip.
     * NounMapping nodes are matched by their indexed {@code ardocoId}; they are not written. Each edge gets an {@code index} property, the position of
     * its noun mapping in the given id list, because the edges themselves have no order and the recommended instance keeps its mappings in a list.
     *
     * @param ardocoId       the ardocoId of the recommended instance
     * @param props          scalar properties; keys must equal the field names of {@link RecommendedInstanceNode}
     * @param nameMappingIds distinct ardocoIds of the name mappings
     * @param typeMappingIds distinct ardocoIds of the type mappings
     * @return the number of requested NounMapping targets that were not found (0 if all edges were created)
     */
    @Query("""
            MERGE (ri:RecommendedInstance {ardocoId: $ardocoId})
            SET ri += $props
            WITH ri
            OPTIONAL MATCH (ri)-[old:HAS_NAME_MAPPING|HAS_TYPE_MAPPING]->()
            DELETE old
            WITH DISTINCT ri
            OPTIONAL MATCH (n:NounMapping) WHERE n.ardocoId IN $nameMappingIds
            WITH ri, collect(DISTINCT n) AS names
            FOREACH (nameMapping IN names | MERGE (ri)-[r:HAS_NAME_MAPPING]->(nameMapping)
                SET r.index = [i IN range(0, size($nameMappingIds) - 1) WHERE $nameMappingIds[i] = nameMapping.ardocoId][0])
            WITH ri, names
            OPTIONAL MATCH (t:NounMapping) WHERE t.ardocoId IN $typeMappingIds
            WITH ri, names, collect(DISTINCT t) AS types
            FOREACH (typeMapping IN types | MERGE (ri)-[r:HAS_TYPE_MAPPING]->(typeMapping)
                SET r.index = [i IN range(0, size($typeMappingIds) - 1) WHERE $typeMappingIds[i] = typeMapping.ardocoId][0])
            RETURN (size($nameMappingIds) - size(names)) + (size($typeMappingIds) - size(types))
            """)
    Long saveWithMappings(@Param("ardocoId") String ardocoId, @Param("props") Map<String, Object> props, @Param("nameMappingIds") List<String> nameMappingIds,
            @Param("typeMappingIds") List<String> typeMappingIds);

    /**
     * Batched form of {@link #saveWithMappings}: the same per-item upsert and edge replacement, for every item in one round trip. Used by the
     * stage-level write-behind (see {@code PersistenceBridge::withDeferredWrites}) to replace N sequential transactions with one.
     * <p>
     * Each map in {@code items} has the same shape as the scalar parameters of {@link #saveWithMappings}: {@code ardocoId} (String), {@code props}
     * (Map), {@code nameMappingIds} (List of String), {@code typeMappingIds} (List of String).
     *
     * @return one description per item with requested NounMapping targets that were not found (empty if all edges were created)
     */
    @Query("""
            UNWIND $items AS item
            MERGE (ri:RecommendedInstance {ardocoId: item.ardocoId})
            SET ri += item.props
            WITH ri, item
            OPTIONAL MATCH (ri)-[old:HAS_NAME_MAPPING|HAS_TYPE_MAPPING]->()
            DELETE old
            WITH DISTINCT ri, item
            OPTIONAL MATCH (n:NounMapping) WHERE n.ardocoId IN item.nameMappingIds
            WITH ri, item, collect(DISTINCT n) AS names
            FOREACH (nameMapping IN names | MERGE (ri)-[r:HAS_NAME_MAPPING]->(nameMapping)
                SET r.index = [i IN range(0, size(item.nameMappingIds) - 1) WHERE item.nameMappingIds[i] = nameMapping.ardocoId][0])
            WITH ri, item, names
            OPTIONAL MATCH (t:NounMapping) WHERE t.ardocoId IN item.typeMappingIds
            WITH item, names, collect(DISTINCT t) AS types, ri
            FOREACH (typeMapping IN types | MERGE (ri)-[r:HAS_TYPE_MAPPING]->(typeMapping)
                SET r.index = [i IN range(0, size(item.typeMappingIds) - 1) WHERE item.typeMappingIds[i] = typeMapping.ardocoId][0])
            WITH item, (size(item.nameMappingIds) - size(names)) + (size(item.typeMappingIds) - size(types)) AS missing
            WHERE missing > 0
            RETURN item.ardocoId + ': ' + toString(missing) + ' NounMapping target(s) missing' AS unresolved
            """)
    List<String> saveAllWithMappings(@Param("items") List<Map<String, Object>> items);
}
