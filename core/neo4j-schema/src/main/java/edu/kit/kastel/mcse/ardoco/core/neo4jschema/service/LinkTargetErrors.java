/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

import org.slf4j.Logger;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherRows;

@Deterministic
final class LinkTargetErrors {

    private static final int MAX_EXAMPLES = 5;

    private final String kind;
    private final SortedMap<String, RelationStats> statsByRelation = new TreeMap<>();

    /**
     * Missing and ambiguous counts of one relation and the first examples.
     */
    private static final class RelationStats {
        private final long[] counts = new long[2];
        private final List<String> examples = new ArrayList<>();
    }

    LinkTargetErrors(String kind) {
        this.kind = kind;
    }

    void missing(String relation, long count, String example) {
        add(relation, 0, count, example);
    }

    void ambiguous(String relation, String example) {
        add(relation, 1, 1, example);
    }

    void recordEdge(String relation, Object sourceId, Object targetId, long sourceMatches, long targetMatches) {
        String example = sourceId + " -> " + targetId + " (source " + describe(sourceMatches) + ", target " + describe(targetMatches) + ")";
        if (sourceMatches == 0 || targetMatches == 0) {
            missing(relation, 1, example);
        } else {
            ambiguous(relation, example);
        }
    }

    void recordEdges(String relation, List<Map<String, Object>> unresolvedRows) {
        String context = "unresolved " + relation + " edge";
        for (Map<String, Object> row : unresolvedRows) {
            recordEdge(relation, CypherRows.required(row, "sourceId", Object.class, context), CypherRows.required(row, "targetId", Object.class, context),
                    CypherRows.required(row, "sourceMatches", Number.class, context).longValue(), CypherRows.required(row, "targetMatches", Number.class,
                            context).longValue());
        }
    }

    boolean hasErrors() {
        return !statsByRelation.isEmpty();
    }

    void throwIfAny(Logger logger) {
        if (!hasErrors()) {
            return;
        }
        String message = message();
        logger.error(message);
        throw new MissingLinkTargetException(message);
    }

    private void add(String relation, int slot, long count, String example) {
        RelationStats stats = statsByRelation.computeIfAbsent(relation, ignored -> new RelationStats());
        stats.counts[slot] += count;
        if (stats.examples.size() < MAX_EXAMPLES) {
            stats.examples.add(example);
        }
    }

    private String message() {
        long total = 0;
        List<String> perRelation = new ArrayList<>();
        List<String> examples = new ArrayList<>();
        for (var entry : statsByRelation.entrySet()) {
            long missingCount = entry.getValue().counts[0];
            long ambiguousCount = entry.getValue().counts[1];
            total += missingCount + ambiguousCount;
            perRelation.add(entry.getKey() + ": " + missingCount + " missing, " + ambiguousCount + " ambiguous");
            for (String example : entry.getValue().examples) {
                examples.add(entry.getKey() + ": " + example);
            }
        }
        return kind + ": " + total + " link target(s) not resolved - " + String.join(", ", perRelation) + "; examples: " + examples;
    }

    private static String describe(long matches) {
        if (matches == 0) {
            return "missing";
        }
        return matches == 1 ? "found" : matches + " matches";
    }
}
