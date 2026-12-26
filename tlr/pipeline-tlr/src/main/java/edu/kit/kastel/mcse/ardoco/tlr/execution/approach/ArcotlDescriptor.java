/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import java.nio.file.Path;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import com.google.auto.service.AutoService;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Arcotl;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ModelInputs;

/**
 * Descriptor of {@link Arcotl}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "arcotl", description = "Recovers trace links between architecture model and code (ArCoTL)")
public final class ArcotlDescriptor implements ApproachDescriptor {
    @Input(InputKind.ARCHITECTURE_MODEL)
    private ArchitectureInput model;

    @Input(InputKind.CODE)
    private Path code;

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        var runner = new Arcotl(projectName);
        runner.setUp(ModelInputs.architecture(model.file(), model.format()), ModelInputs.code(code), configs, outputDirectory.toFile());
        return runner;
    }
}
