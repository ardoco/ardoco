/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherBatches;

/**
 * Writes relationships between nodes that are already stored, for the architecture and code model services. Rows are sent in chunks of at most
 * {@value CypherBatches#CHUNK_SIZE} with one {@code UNWIND} statement each. Every endpoint is looked up by {@code ardocoId} with the
 * {@code Traceable(ardocoId)} index, and a relationship is created only if its source and its target each match exactly one node. The statement
 * returns every other row, and the rows are recorded in the given {@link LinkTargetErrors} under the relationship type. Cypher cannot take a label
 * or a relationship type as a parameter, so both are part of the statement text.
 */
@Deterministic
final class EdgeWriter {

    private EdgeWriter() {
        throw new IllegalAccessError();
    }

    /**
     * Writes one relationship from the model node to each item.
     *
     * @param neo4jClient      the client that runs the statements
     * @param modelLabel       the label of the model node, matched by {@code modelId}
     * @param itemLabels       the labels of the item nodes, including {@code Traceable}
     * @param relationshipType the type of the relationships
     * @param modelId          the {@code modelId} of the model node
     * @param itemIds          the {@code ardocoId} of each item, in order
     * @param errors           collects the items that do not match exactly one node
     */
    static void writeModelToItemEdges(Neo4jClient neo4jClient, String modelLabel, String itemLabels, String relationshipType, String modelId,
            List<String> itemIds, LinkTargetErrors errors) {
        if (itemIds.isEmpty()) {
            return;
        }
        String statement = modelToItemStatement(modelLabel, itemLabels, relationshipType);
        for (List<String> idChunk : CypherBatches.chunk(itemIds)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query(statement)
                    .bind(modelId)
                    .to("modelId")
                    .bind(idChunk)
                    .to("itemIds")
                    .fetch()
                    .all());
            errors.recordEdges(relationshipType, unresolved);
        }
    }

    /**
     * Writes one relationship per row from its source node to its target node.
     *
     * @param neo4jClient      the client that runs the statements
     * @param sourceLabels     the labels of the source nodes, including {@code Traceable}
     * @param targetLabels     the labels of the target nodes, including {@code Traceable}
     * @param relationshipType the type of the relationships
     * @param edges            one map per relationship with the {@code sourceId} and the {@code targetId}
     * @param errors           collects the rows whose source or target does not match exactly one node
     */
    static void writeItemToItemEdges(Neo4jClient neo4jClient, String sourceLabels, String targetLabels, String relationshipType,
            List<Map<String, Object>> edges, LinkTargetErrors errors) {
        if (edges.isEmpty()) {
            return;
        }
        String statement = itemToItemStatement(sourceLabels, targetLabels, relationshipType);
        for (List<Map<String, Object>> chunk : CypherBatches.chunk(edges)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query(statement).bind(chunk).to("edges").fetch().all());
            errors.recordEdges(relationshipType, unresolved);
        }
    }

    static String modelToItemStatement(String modelLabel, String itemLabels, String relationshipType) {
        return """
                MATCH (m:%s {modelId: $modelId})
                UNWIND range(0, size($itemIds) - 1) AS index
                WITH m, index, $itemIds[index] AS itemId
                OPTIONAL MATCH (n:%s {ardocoId: itemId}) USING INDEX SEEK n:Traceable(ardocoId)
                WITH m, index, itemId, collect(n) AS targets
                FOREACH (target IN CASE WHEN size(targets) = 1 THEN targets ELSE [] END | CREATE (m)-[:%s]->(target))
                WITH itemId, size(targets) AS targetMatches
                WHERE targetMatches <> 1
                RETURN $modelId AS sourceId, itemId AS targetId, 1 AS sourceMatches, targetMatches
                """.formatted(modelLabel, itemLabels, relationshipType);
    }

    static String itemToItemStatement(String sourceLabels, String targetLabels, String relationshipType) {
        return """
                UNWIND range(0, size($edges) - 1) AS index
                WITH index, $edges[index] AS edge
                OPTIONAL MATCH (s:%s {ardocoId: edge.sourceId}) USING INDEX SEEK s:Traceable(ardocoId)
                WITH index, edge, collect(s) AS sources
                OPTIONAL MATCH (t:%s {ardocoId: edge.targetId}) USING INDEX SEEK t:Traceable(ardocoId)
                WITH index, edge, sources, collect(t) AS targets
                FOREACH (s IN CASE WHEN size(sources) = 1 AND size(targets) = 1 THEN sources ELSE [] END |
                    FOREACH (t IN targets | CREATE (s)-[:%s]->(t)))
                WITH edge, size(sources) AS sourceMatches, size(targets) AS targetMatches
                WHERE sourceMatches <> 1 OR targetMatches <> 1
                RETURN edge.sourceId AS sourceId, edge.targetId AS targetId, sourceMatches, targetMatches
                """.formatted(sourceLabels, targetLabels, relationshipType);
    }
}
