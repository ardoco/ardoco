/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;

/**
 * Helpers shared by the services and mappers that write the graph with {@code UNWIND} queries: the number of rows sent in one query, splitting a list
 * into such chunks, optional node properties, node creation by label, and the confidence value stored for a trace link without a confidence.
 */
@Deterministic
public final class CypherBatches {

    /**
     * Maximum number of rows passed to one {@code UNWIND} query. Large models are written in several queries of this size, so a single query never
     * carries the whole model.
     */
    public static final int CHUNK_SIZE = 2000;

    /**
     * Confidence stored for a trace link or text inconsistency that has none, and assumed when a stored link carries no confidence. Only recommendation
     * and named-entity links and the text-entity-absent inconsistency have a confidence of zero or more. The Cypher queries use the same literal
     * {@code -1.0}.
     */
    public static final double NO_CONFIDENCE = -1.0;

    private CypherBatches() {
        throw new IllegalAccessError();
    }

    /**
     * Splits a list into consecutive views of at most {@link #CHUNK_SIZE} elements.
     *
     * @param items the list to split
     * @param <T>   the element type
     * @return the chunks in list order; empty for an empty list
     */
    public static <T> List<List<T>> chunk(List<T> items) {
        List<List<T>> chunks = new ArrayList<>();
        for (int start = 0; start < items.size(); start += CHUNK_SIZE) {
            chunks.add(items.subList(start, Math.min(start + CHUNK_SIZE, items.size())));
        }
        return chunks;
    }

    /**
     * Puts the value into the property map unless it is {@code null}, so an absent value leaves the node property unset instead of storing
     * {@code null}.
     *
     * @param map   the property map of a node
     * @param key   the property name
     * @param value the value, may be {@code null}
     */
    public static void putIfNotNull(Map<String, Object> map, String key, @Nullable Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    /**
     * Creates one node per property map, all with the given labels, in queries of at most {@link #CHUNK_SIZE} nodes.
     *
     * @param neo4jClient the client that runs the queries
     * @param labels      the labels of every node, joined with {@code :}
     * @param items       the property maps, one per node
     */
    public static void createNodesByLabel(Neo4jClient neo4jClient, String labels, Collection<Map<String, Object>> items) {
        if (items.isEmpty()) {
            return;
        }
        for (List<Map<String, Object>> chunk : chunk(new ArrayList<>(items))) {
            neo4jClient.query("""
                    UNWIND $items AS item
                    CREATE (n:%s)
                    SET n += item
                    """.formatted(labels)).bind(chunk).to("items").run();
        }
    }
}
