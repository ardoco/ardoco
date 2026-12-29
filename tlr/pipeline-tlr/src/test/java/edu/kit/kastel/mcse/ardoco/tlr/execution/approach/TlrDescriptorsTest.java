/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDefinition;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachField;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Arcotl;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Ardocode;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Swattr;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Transarc;

/**
 * Checks that the TLR descriptors are registered and create runners that are set up. Uses the TeaStore inputs of the pipeline-core test resources; the
 * runners are not run.
 */
class TlrDescriptorsTest {

    @TempDir
    private Path directory;

    private Path documentation;
    private ArchitectureInput model;
    private Path codeModel;
    private Path output;

    @BeforeEach
    void copyInputs() throws IOException {
        documentation = copyResource("/teastore.txt", "teastore.txt");
        model = new ArchitectureInput(copyResource("/teastore.repository", "teastore.repository"), ModelFormat.PCM);
        codeModel = copyResource("/code/teastore/codeModel.acm", "codeModel.acm");
        output = Files.createDirectory(directory.resolve("output"));
    }

    @Test
    void swattr() {
        var runner = createRunner("swattr", SwattrDescriptor.class, Map.of(InputKind.TEXT, documentation, InputKind.ARCHITECTURE_MODEL, model));
        assertThat(runner).isInstanceOf(Swattr.class);
    }

    @Test
    void arcotl() {
        var runner = createRunner("arcotl", ArcotlDescriptor.class, Map.of(InputKind.ARCHITECTURE_MODEL, model, InputKind.CODE, codeModel));
        assertThat(runner).isInstanceOf(Arcotl.class);
    }

    @Test
    void transarc() {
        var runner = createRunner("transarc", TransarcDescriptor.class, Map.of(InputKind.TEXT, documentation, InputKind.ARCHITECTURE_MODEL, model,
                InputKind.CODE, codeModel));
        assertThat(runner).isInstanceOf(Transarc.class);
    }

    @Test
    void ardocode() {
        var runner = createRunner("ardocode", ArdocodeDescriptor.class, Map.of(InputKind.TEXT, documentation, InputKind.CODE, codeModel));
        assertThat(runner).isInstanceOf(Ardocode.class);
    }

    private ArdocoRunner createRunner(String name, Class<? extends ApproachDescriptor> type, Map<InputKind, Object> inputs) {
        ApproachDefinition definition = ApproachRegistry.load().find(name).orElseThrow();
        assertThat(definition.type()).isEqualTo(type);
        assertThat(definition.parameters()).isEmpty();
        assertThat(definition.inputs().collect(ApproachField::inputKind)).containsExactlyInAnyOrderElementsOf(inputs.keySet());
        assertThat(definition.inputs().allSatisfy(ApproachField::isRequired)).isTrue();

        ApproachDescriptor descriptor = definition.newInstance();
        for (var input : inputs.entrySet()) {
            definition.input(input.getKey()).orElseThrow().set(descriptor, input.getValue());
        }
        ArdocoRunner runner = descriptor.create("teastore", SortedMaps.immutable.empty(), output);
        assertThat(runner.isSetUp()).isTrue();
        return runner;
    }

    private Path copyResource(String resource, String fileName) throws IOException {
        Path target = directory.resolve(fileName);
        try (InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource)) {
            Files.copy(stream, target);
        }
        return target;
    }
}
