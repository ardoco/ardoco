/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import edu.kit.kastel.mcse.ardoco.core.common.AggregationFunctions;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;

/**
 * Checks that a {@link Confidence} gives bit-identical values for the same sequence of additions. The values differ by many orders of magnitude, so adding
 * them in another order changes the last bits of a sum. Every run uses new claimant objects, whose identity hash codes differ from run to run.
 */
class ConfidenceAggregationOrderTest {

    private static final double[] VALUES = { 0.00979, 0.0579, 2.52e-9, 0.0000449, 4.48e-8, 0.676 };
    private static final int RUNS = 1000;

    @ParameterizedTest
    @EnumSource(AggregationFunctions.class)
    void aggregatesClaimantsInTheOrderTheyWereAdded(AggregationFunctions function) {
        List<Double> maximumPerClaimant = Arrays.stream(VALUES).boxed().toList();
        List<Double> allAdded = new ArrayList<>();
        for (double value : VALUES) {
            allAdded.add(value);
            allAdded.add(value / 2);
        }
        double expected = function.applyAsDouble(function == AggregationFunctions.ROLLING_AVERAGE ? allAdded : maximumPerClaimant);

        for (int run = 0; run < RUNS; run++) {
            var confidence = new Confidence(function);
            for (double value : VALUES) {
                Claimant claimant = new Claimant() {
                };
                confidence.addAgentConfidence(claimant, value);
                confidence.addAgentConfidence(claimant, value / 2);
            }
            double actual = confidence.getConfidence();
            int currentRun = run;
            assertEquals(Double.doubleToRawLongBits(expected), Double.doubleToRawLongBits(actual),
                    () -> "run " + currentRun + ": expected " + expected + " but was " + actual);
        }
    }
}
