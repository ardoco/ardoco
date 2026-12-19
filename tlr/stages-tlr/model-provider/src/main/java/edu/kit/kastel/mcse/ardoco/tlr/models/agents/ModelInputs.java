/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.agents;

import java.nio.file.Files;
import java.nio.file.Path;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.CodeConfiguration.CodeConfigurationType;

/**
 * Converts the standard inputs of approach descriptors into the configurations of the TLR runners.
 */
public final class ModelInputs {
    private ModelInputs() {
        throw new IllegalAccessError();
    }

    /**
     * Converts an architecture model file and its format into an architecture configuration (without metamodel; the runners define it).
     *
     * @param file   the architecture model file
     * @param format the format of the architecture model
     * @return the architecture configuration
     */
    public static ArchitectureConfiguration architecture(Path file, ModelFormat format) {
        return new ArchitectureConfiguration(file.toFile(), format);
    }

    /**
     * Converts a code path into a code configuration (without metamodel; the runners define it). A directory is read as source code, a file as code model
     * ({@code .acm}).
     *
     * @param code the source code directory or code model file
     * @return the code configuration
     */
    public static CodeConfiguration code(Path code) {
        CodeConfigurationType type = Files.isDirectory(code) ? CodeConfigurationType.DIRECTORY : CodeConfigurationType.ACM_FILE;
        return new CodeConfiguration(code.toFile(), type);
    }
}
