/* Licensed under MIT 2022-2026. */
package edu.kit.kastel.mcse.ardoco.core.data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.AggregationFunctions;
import edu.kit.kastel.mcse.ardoco.core.common.tuple.Triple;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;

/**
 * Represents a confidence value for a result, aggregating confidences from multiple claimants using a specified aggregation function.
 */
@Deterministic
public final class Confidence implements Comparable<Confidence>, Serializable {

    @Serial
    private static final long serialVersionUID = 4307327201754195030L;

    private final AggregationFunctions confidenceAggregator;

    // Claimant, Confidence, MethodName
    private List<Triple<Claimant, Double, String>> agentConfidences;

    /**
     * Constructor for the confidence with a given aggregator function.
     *
     * @param confidenceAggregator the aggregation function for the confidence
     */
    public Confidence(AggregationFunctions confidenceAggregator) {
        this.confidenceAggregator = confidenceAggregator;
        this.agentConfidences = new ArrayList<>();
    }

    private Confidence(AggregationFunctions confidenceAggregator, List<Triple<Claimant, Double, String>> agentConfidence) {
        this(confidenceAggregator);
        this.agentConfidences = new ArrayList<>(agentConfidence);
    }

    /**
     * Returns the set of claimants that contribute to this confidence
     *
     * @return the claimants
     */
    public Set<Claimant> getClaimants() {
        Set<Claimant> identitySet = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var confidence : this.agentConfidences) {
            identitySet.add(confidence.first());
        }
        return identitySet;
    }

    /**
     * Creates a copy of this confidence object.
     *
     * @return a new instance of Confidence with the same properties
     */
    public Confidence createCopy() {
        return new Confidence(this.confidenceAggregator, this.agentConfidences);
    }

    /**
     * Add a confidence of an agent ({@link Claimant}.
     *
     * @param claimant   the claimant
     * @param confidence the confidence
     */
    public void addAgentConfidence(Claimant claimant, double confidence) {
        String method = this.getMethodInClaimant(claimant);
        this.agentConfidences.add(new Triple<>(claimant, confidence, method));
    }

    private String getMethodInClaimant(Claimant claimant) {
        var trace = new Exception().getStackTrace();
        for (var te : trace) {
            if (te.getClassName().equals(claimant.getClass().getName())) {
                return te.getMethodName();
            }
        }
        return "Unknown Method";
    }

    @Override
    public int compareTo(Confidence o) {
        if (this.equals(o)) {
            return 0;
        }
        return Double.compare(this.getConfidence(), o.getConfidence());
    }

    @Override
    public String toString() {
        return "Confidence{" + this.confidenceAggregator + "=>" + this.getConfidence() + '}';
    }

    /**
     * Returns the (aggregated) confidence value. Except for the rolling average, the confidences of each claimant are first reduced to their maximum, and
     * the aggregation function gets these maxima in the order in which the claimants added their first confidence. The order is fixed because floating-point
     * sums depend on the order of their terms: claimants do not define their own hash codes, so an order taken from a hash map would change from run to run,
     * and with it the last bits of the result. The same sequence of additions therefore always gives the same value.
     *
     * @return the (aggregated) confidence value
     */
    public double getConfidence() {
        if (this.agentConfidences.isEmpty()) {
            return 0;
        }
        if (this.confidenceAggregator == AggregationFunctions.ROLLING_AVERAGE) {
            // No aggregate
            return this.confidenceAggregator.applyAsDouble(this.agentConfidences.stream().map(Triple::second).toList());
        }
        var groupAggregator = AggregationFunctions.MAX;
        var claimantGroupings = this.agentConfidences.stream().collect(Collectors.groupingBy(Triple::first, LinkedHashMap::new, Collectors.toList())).values();
        var claimantConfidences = claimantGroupings.stream().map(l -> l.stream().map(Triple::second).toList()).map(groupAggregator::applyAsDouble).toList();
        return this.confidenceAggregator.applyAsDouble(claimantConfidences);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.agentConfidences, this.confidenceAggregator);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || this.getClass() != obj.getClass()) {
            return false;
        }
        var other = (Confidence) obj;
        return Objects.equals(this.agentConfidences, other.agentConfidences) && this.confidenceAggregator == other.confidenceAggregator;
    }

    public void addAllConfidences(Confidence other) {
        this.agentConfidences.addAll(other.agentConfidences);
    }

    /**
     * Returns the function that aggregates the claims of this confidence.
     *
     * @return the aggregation function
     */
    public AggregationFunctions getAggregationFunction() {
        return this.confidenceAggregator;
    }

    /**
     * Returns the claims of this confidence in the order they were added: the claimant, the claimed value and the method of the claimant that
     * added it.
     *
     * @return an unmodifiable copy of the claims
     */
    public List<Triple<Claimant, Double, String>> getClaims() {
        return List.copyOf(this.agentConfidences);
    }
}
