/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.CodeConfiguration.CodeConfigurationType;

class ModelInputsTest {

    @TempDir
    private Path directory;

    @Test
    void convertsArchitectureInput() throws IOException {
        Path file = Files.writeString(directory.resolve("model.uml"), "<uml/>");

        var configuration = ModelInputs.architecture(file, ModelFormat.UML);

        assertThat(configuration.architectureFile()).isEqualTo(file.toFile());
        assertThat(configuration.type()).isEqualTo(ModelFormat.UML);
        assertThat(configuration.metamodel()).isNull();
    }

    @Test
    void readsDirectoryAsSourceCode() throws IOException {
        Path code = Files.createDirectory(directory.resolve("src"));

        var configuration = ModelInputs.code(code);

        assertThat(configuration.code()).isEqualTo(code.toFile());
        assertThat(configuration.type()).isEqualTo(CodeConfigurationType.DIRECTORY);
    }

    @Test
    void readsFileAsCodeModel() throws IOException {
        Path code = Files.writeString(directory.resolve("codeModel.acm"), "{}");

        var configuration = ModelInputs.code(code);

        assertThat(configuration.code()).isEqualTo(code.toFile());
        assertThat(configuration.type()).isEqualTo(CodeConfigurationType.ACM_FILE);
    }
}
