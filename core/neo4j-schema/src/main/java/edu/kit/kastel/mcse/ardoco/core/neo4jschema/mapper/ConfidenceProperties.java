/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.tuple.Triple;
import edu.kit.kastel.mcse.ardoco.core.data.Confidence;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;

/**
 * Turns a {@link Confidence} into the graph properties that keep everything behind its value: the name of its aggregation function and its claims as
 * three parallel lists in claim order, the class name of each claimant, the claimed value and the method of the claimant that made the claim. A
 * graph cannot store the claimant objects themselves; their class names identify them, as every claimant of the pipelines is one object per class.
 */
@Deterministic
public final class ConfidenceProperties {

    /** Name of the {@code AggregationFunctions} constant. */
    public static final String AGGREGATION_FUNCTION = "aggregationFunction";
    /** Class names of the claimants, one per claim. */
    public static final String CLAIMANTS = "claimants";
    /** Claimed values, one per claim. */
    public static final String CLAIM_VALUES = "claimValues";
    /** Methods of the claimants that made the claims, one per claim. */
    public static final String CLAIM_METHODS = "claimMethods";

    private ConfidenceProperties() {
    }

    /**
     * Puts the four properties of a confidence into a property map; puts nothing for {@code null}.
     *
     * @param properties the property map to fill
     * @param confidence the confidence, or {@code null} if the element has none
     */
    public static void put(Map<String, Object> properties, @Nullable Confidence confidence) {
        if (confidence == null) {
            return;
        }
        List<String> claimants = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        List<String> methods = new ArrayList<>();
        for (Triple<Claimant, Double, String> claim : confidence.getClaims()) {
            claimants.add(claim.first().getClass().getName());
            values.add(claim.second());
            methods.add(claim.third());
        }
        properties.put(AGGREGATION_FUNCTION, confidence.getAggregationFunction().name());
        properties.put(CLAIMANTS, claimants);
        properties.put(CLAIM_VALUES, values);
        properties.put(CLAIM_METHODS, methods);
    }
}
