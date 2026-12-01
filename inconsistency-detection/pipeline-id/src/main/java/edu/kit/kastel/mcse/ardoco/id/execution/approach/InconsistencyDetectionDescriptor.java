/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.execution.approach;

import java.nio.file.Path;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import com.google.auto.service.AutoService;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.id.execution.runner.InconsistencyDetection;

/**
 * Descriptor of {@link InconsistencyDetection}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "inconsistency", description = "Detects inconsistencies between architecture documentation and architecture model: elements found only in the text or only in the model")
public final class InconsistencyDetectionDescriptor implements ApproachDescriptor {
    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.ARCHITECTURE_MODEL)
    private ArchitectureInput model;

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        var runner = new InconsistencyDetection(projectName);
        runner.setUp(documentation.toFile(), model.file().toFile(), model.format(), configs, outputDirectory.toFile());
        return runner;
    }
}
