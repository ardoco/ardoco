/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import java.nio.file.Path;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import com.google.auto.service.AutoService;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Ardocode;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ModelInputs;

/**
 * Descriptor of {@link Ardocode}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "ardocode", description = "Recovers trace links between architecture documentation and code directly, without architecture model (ArDoCode)")
public final class ArdocodeDescriptor implements ApproachDescriptor {
    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.CODE)
    private Path code;

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        var runner = new Ardocode(projectName);
        runner.setUp(documentation.toFile(), ModelInputs.code(code), configs, outputDirectory.toFile());
        return runner;
    }
}
