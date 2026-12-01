/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;

/**
 * Test descriptor that uses every supported kind of field. Registered as service for the registry tests only (see ApproachRegistryTest).
 */
@Approach(name = "test-example", description = "Example approach for tests")
public class ExampleApproachDescriptor implements ApproachDescriptor {

    public enum Strategy {
        FAST, THOROUGH, RANDOM
    }

    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.ARCHITECTURE_MODEL)
    private @Nullable ArchitectureInput model;

    @Input(value = InputKind.CODE, description = "Code of the example")
    private @Nullable Path code;

    @Parameter(name = "strategy", description = "The main strategy")
    private Strategy strategy;

    @Parameter(name = "fallback-strategies", description = "Fallback strategies")
    private List<Strategy> fallbackStrategies = List.of(Strategy.FAST);

    @Parameter(name = "labels", description = "Labels")
    private List<String> labels = List.of();

    @Parameter(name = "label", description = "A label")
    private String label = "default";

    @Parameter(name = "iterations", description = "Number of iterations")
    private Integer iterations = 3;

    @Parameter(name = "limit", description = "An optional limit")
    private @Nullable Integer limit;

    @Parameter(name = "threshold", description = "A threshold")
    private Double threshold = 0.5;

    @Parameter(name = "weight", description = "A required weight")
    private Double weight;

    @Parameter(name = "verbose-output", description = "A flag")
    private Boolean verboseOutput = Boolean.FALSE;

    @Parameter(name = "enabled", description = "A boxed flag")
    private Boolean enabled = Boolean.TRUE;

    @Parameter(name = "extra-file", description = "An extra file")
    private @Nullable Path extraFile;

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        return new ExampleRunner(projectName, this);
    }

    public Path documentation() {
        return documentation;
    }

    public @Nullable ArchitectureInput model() {
        return model;
    }

    public Strategy strategy() {
        return strategy;
    }

    public List<Strategy> fallbackStrategies() {
        return fallbackStrategies;
    }

    /**
     * Runner that only records the descriptor it was created from.
     */
    public static final class ExampleRunner extends ArdocoRunner {
        private final ExampleApproachDescriptor descriptor;

        ExampleRunner(String projectName, ExampleApproachDescriptor descriptor) {
            super(projectName);
            this.descriptor = descriptor;
            this.isSetUp = true;
        }

        public ExampleApproachDescriptor descriptor() {
            return descriptor;
        }
    }
}
