/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.nio.file.Path;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;

/**
 * Test descriptor without fields. Registered as service for the registry tests only (see ApproachRegistryTest).
 */
@Approach(name = "test-minimal", description = "Minimal approach for tests")
public class MinimalApproachDescriptor implements ApproachDescriptor {
    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        throw new UnsupportedOperationException("Not used in tests");
    }
}
