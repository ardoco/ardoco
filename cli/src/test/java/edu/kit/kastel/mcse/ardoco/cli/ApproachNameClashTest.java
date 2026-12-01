/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDefinition;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachField;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Parameter;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import picocli.CommandLine.Model.CommandSpec;

/**
 * Checks that no approach uses a name that the CLI itself needs: picocli fails to build the command line on such a clash, which would break every
 * invocation.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApproachNameClashTest {
    private final Set<String> reservedCommands = Set.of(ArdocoCli.CONFIG_COMMAND, ArdocoCli.EXTRACT_COMMAND);
    private final Set<String> reservedOptions = reservedOptions();

    @Test
    void registeredApproachesDoNotClashWithTheCli() {
        assertThat(clashes(ApproachRegistry.load())).isEmpty();
    }

    @Test
    void detectsClashingApproachName() {
        assertThat(clashes(ApproachRegistry.of(List.of(ClashingNameDescriptor.class)))).hasSize(1).first().asString().contains("config");
    }

    @Test
    void detectsClashingExtractApproachName() {
        assertThat(clashes(ApproachRegistry.of(List.of(ClashingExtractNameDescriptor.class)))).hasSize(1).first().asString().contains("extract");
    }

    @Test
    void detectsClashingOptionNames() {
        assertThat(clashes(ApproachRegistry.of(List.of(ClashingOptionDescriptor.class)))).hasSize(2)
                .anyMatch(clash -> clash.contains("--config"))
                .anyMatch(clash -> clash.contains("--verbose"));
    }

    private MutableList<String> clashes(ApproachRegistry registry) {
        MutableList<String> clashes = Lists.mutable.empty();
        for (ApproachDefinition approach : registry.approaches()) {
            if (this.reservedCommands.contains(approach.name())) {
                clashes.add("Approach " + approach.name() + " clashes with the built-in command " + approach.name());
            }
            MutableList<String> options = Lists.mutable.of(InputKind.MODEL_FORMAT_OPTION);
            for (ApproachField field : approach.fields()) {
                options.addAll(field.optionNames().castToList());
            }
            for (String option : options) {
                if (this.reservedOptions.contains(option)) {
                    clashes.add("Approach " + approach.name() + ": option " + option + " clashes with an option of the CLI");
                }
            }
        }
        return clashes;
    }

    /** The option names of the commands of the approaches that are defined by the CLI: the common options and the help option. */
    private Set<String> reservedOptions() {
        CommandSpec spec = CommandSpec.create();
        new CommonOptions().addTo(spec);
        ArdocoCli.addHelpOption(spec);
        return Set.copyOf(spec.optionsMap().keySet());
    }

    @Approach(name = "config", description = "Clashes with the config command")
    static final class ClashingNameDescriptor implements ApproachDescriptor {
        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            throw new UnsupportedOperationException();
        }
    }

    @Approach(name = "extract", description = "Clashes with the extract command")
    static final class ClashingExtractNameDescriptor implements ApproachDescriptor {
        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            throw new UnsupportedOperationException();
        }
    }

    @Approach(name = "clashing-option", description = "Clashes with common options")
    static final class ClashingOptionDescriptor implements ApproachDescriptor {
        @Parameter(name = "config", description = "Clashes with --config")
        private String config = "";

        @Parameter(name = "verbose", description = "Clashes with --verbose")
        private String verbose = "";

        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            throw new UnsupportedOperationException();
        }
    }
}
