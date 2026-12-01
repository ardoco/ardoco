/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.execution.approach;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachField;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.id.execution.runner.InconsistencyDetection;

/**
 * Checks that the inconsistency detection descriptor is registered and creates a runner that is set up. Uses the TeaStore inputs of the pipeline-core test
 * resources; the runner is not run.
 */
class InconsistencyDetectionDescriptorTest {

    @TempDir
    private Path directory;

    @Test
    void createsRunnerThatIsSetUp() throws IOException {
        var definition = ApproachRegistry.load().find("inconsistency").orElseThrow();
        assertThat(definition.type()).isEqualTo(InconsistencyDetectionDescriptor.class);
        assertThat(definition.parameters()).isEmpty();
        assertThat(definition.inputs().collect(ApproachField::inputKind)).containsExactly(InputKind.TEXT, InputKind.ARCHITECTURE_MODEL);
        assertThat(definition.inputs().allSatisfy(ApproachField::isRequired)).isTrue();

        var descriptor = definition.newInstance();
        definition.input(InputKind.TEXT).orElseThrow().set(descriptor, copyResource("/teastore.txt", "teastore.txt"));
        definition.input(InputKind.ARCHITECTURE_MODEL)
                .orElseThrow()
                .set(descriptor, new ArchitectureInput(copyResource("/teastore.repository", "teastore.repository"), ModelFormat.PCM));
        var runner = descriptor.create("teastore", SortedMaps.immutable.empty(), Files.createDirectory(directory.resolve("output")));

        assertThat(runner).isInstanceOf(InconsistencyDetection.class);
        assertThat(runner.isSetUp()).isTrue();
    }

    private Path copyResource(String resource, String fileName) throws IOException {
        Path target = directory.resolve(fileName);
        try (InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource)) {
            Files.copy(stream, target);
        }
        return target;
    }
}
