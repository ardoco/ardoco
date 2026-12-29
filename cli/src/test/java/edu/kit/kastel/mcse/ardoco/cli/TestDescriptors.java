/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelStates;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Parameter;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.core.pipeline.AbstractPipelineStep;

/**
 * Approach descriptors for the CLI tests. They are not registered as services; tests create the registry with
 * {@link edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry#of(Iterable)}.
 */
final class TestDescriptors {
    /** The file in the output directory to which {@link RecordingDescriptor} writes the values of its fields. */
    static final String VALUES_FILE = "values.txt";

    private TestDescriptors() {
        throw new IllegalAccessError();
    }

    enum Strategy {
        FAST, THOROUGH, RANDOM
    }

    enum Failure {
        INVALID_INPUT, THROW_ON_CREATE, NOT_SET_UP, NO_RESULT, THROW_ON_RUN, NO_FILES
    }

    /**
     * Writes the values of its fields to {@value #VALUES_FILE} and returns a runner with an empty pipeline step.
     */
    @Approach(name = "test-recording", description = "Records its inputs and parameters (100% test)")
    public static final class RecordingDescriptor implements ApproachDescriptor {
        @Input(InputKind.TEXT)
        private Path documentation;

        @Input(InputKind.ARCHITECTURE_MODEL)
        private @Nullable ArchitectureInput model;

        @Input(InputKind.CODE)
        private @Nullable Path code;

        @Parameter(name = "strategy", description = "The main strategy")
        private Strategy strategy;

        @Parameter(name = "fallback", description = "Fallback strategies")
        private List<Strategy> fallback = List.of(Strategy.FAST);

        @Parameter(name = "labels", description = "Labels")
        private List<String> labels = List.of();

        @Parameter(name = "iterations", description = "Number of iterations")
        private Integer iterations = 3;

        @Parameter(name = "threshold", description = "A threshold")
        private Double threshold = 0.5;

        @Parameter(name = "flag", description = "A flag")
        private Boolean flag = Boolean.FALSE;

        @Parameter(name = "label", description = "An optional label")
        private @Nullable String label;

        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            List<String> values = List.of("project=" + projectName, "documentation=" + documentation, "model=" + model, "code=" + code, "strategy=" + strategy,
                    "fallback=" + fallback, "labels=" + labels, "iterations=" + iterations, "threshold=" + threshold, "flag=" + flag, "label=" + label,
                    "configs=" + configs);
            // Written while the pipeline runs, like the results of a real runner
            Runnable writeValues = () -> {
                try {
                    Files.write(outputDirectory.resolve(VALUES_FILE), values, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            };
            return new TestRunner(projectName, outputDirectory, true, true, new EmptyStep("recording", false, writeValues));
        }
    }

    /**
     * Fails in the way given by its parameter.
     */
    @Approach(name = "test-failing", description = "Fails")
    public static final class FailingDescriptor implements ApproachDescriptor {
        @Input(InputKind.TEXT)
        private Path documentation;

        @Parameter(name = "failure", description = "How to fail")
        private Failure failure;

        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            return switch (failure) {
                case INVALID_INPUT -> throw new IllegalArgumentException("broken input");
                case THROW_ON_CREATE -> throw new IllegalStateException("broken setup");
                case NOT_SET_UP -> new TestRunner(projectName, outputDirectory, false, true);
                case NO_RESULT -> new TestRunner(projectName, outputDirectory, true, false);
                case NO_FILES -> new TestRunner(projectName, createDirectory(outputDirectory.resolveSibling("elsewhere")), true, true);
                case THROW_ON_RUN -> new TestRunner(projectName, outputDirectory, true, true, new EmptyStep("failing", true));
            };
        }
    }

    /**
     * Requires at least one of its optional inputs and rejects the {@link Strategy#RANDOM} strategy without code, via {@link ApproachDescriptor#validate()}.
     */
    @Approach(name = "test-validating", description = "Validates its fields as a whole")
    public static final class ValidatingDescriptor implements ApproachDescriptor {
        @Input(InputKind.TEXT)
        private Path documentation;

        @Input(InputKind.ARCHITECTURE_MODEL)
        private @Nullable ArchitectureInput model;

        @Input(InputKind.CODE)
        private @Nullable Path code;

        @Parameter(name = "strategy", description = "The strategy")
        private Strategy strategy = Strategy.FAST;

        @Override
        public ImmutableList<String> validate() {
            MutableList<String> problems = Lists.mutable.empty();
            if (model == null && code == null) {
                problems.add("At least one of --model and --code is required");
            }
            if (strategy == Strategy.RANDOM && code == null) {
                problems.add("Strategy RANDOM requires --code");
            }
            return problems.toImmutable();
        }

        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            return new TestRunner(projectName, outputDirectory, true, true);
        }
    }

    private static Path createDirectory(Path directory) {
        try {
            return Files.createDirectories(directory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Runner with an empty model state and a single pipeline step, so that the results can be written; {@code run()} returns null if the pipeline has no
     * steps.
     */
    static final class TestRunner extends ArdocoRunner {
        TestRunner(String projectName, Path outputDirectory, boolean setUp, boolean withStep) {
            this(projectName, outputDirectory, setUp, withStep, null);
        }

        TestRunner(String projectName, Path outputDirectory, boolean setUp, boolean withStep, @Nullable EmptyStep step) {
            super(projectName);
            getArdoco().getDataRepository().addData(ModelStates.ID, new ModelStates());
            if (withStep) {
                getArdoco().addPipelineStep(step == null ? new EmptyStep("empty", false) : step);
            }
            setOutputDirectory(outputDirectory.toFile());
            this.isSetUp = setUp;
        }
    }

    /**
     * Pipeline step that does nothing or fails.
     */
    static final class EmptyStep extends AbstractPipelineStep {
        private final boolean fail;
        private final @Nullable Runnable action;

        EmptyStep(String id, boolean fail) {
            this(id, fail, null);
        }

        EmptyStep(String id, boolean fail, @Nullable Runnable action) {
            super(id, new DataRepository());
            this.fail = fail;
            this.action = action;
        }

        @Override
        protected void process() {
            if (fail) {
                throw new IllegalStateException("step failed");
            }
            if (action != null) {
                action.run();
            }
        }

        @Override
        protected void before() {
            // nothing to do
        }

        @Override
        protected void after() {
            // nothing to do
        }

        @Override
        protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
            // nothing to configure
        }
    }
}
