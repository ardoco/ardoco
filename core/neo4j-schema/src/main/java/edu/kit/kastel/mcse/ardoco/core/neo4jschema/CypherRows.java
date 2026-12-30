/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.Map;
import java.util.Objects;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;

/**
 * Reads values from Cypher result rows that the query always returns. A missing value means the query or the graph is broken, so the read fails early with
 * the key and the context in the message instead of passing {@code null} on.
 */
@Deterministic
public final class CypherRows {

    private CypherRows() {
        throw new IllegalAccessError();
    }

    /**
     * Returns the value of a column that the query always returns.
     *
     * @param row     the result row
     * @param key     the column name
     * @param type    the expected type of the value
     * @param context what the row was read for, used in the error message
     * @param <T>     the expected type
     * @return the value, never {@code null}
     * @throws NullPointerException if the row has no value for the key
     * @throws ClassCastException   if the value is not of the expected type
     */
    public static <T> T required(Map<String, ?> row, String key, Class<T> type, String context) {
        return type.cast(Objects.requireNonNull(row.get(key), () -> "Cypher result has no value for '" + key + "' (" + context + ")"));
    }
}
