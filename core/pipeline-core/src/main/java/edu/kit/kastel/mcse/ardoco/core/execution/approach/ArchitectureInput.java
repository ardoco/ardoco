/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.nio.file.Path;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;

/**
 * The value of an {@link InputKind#ARCHITECTURE_MODEL} input: the model file and its format.
 *
 * @param file   the architecture model file
 * @param format the format of the architecture model
 */
public record ArchitectureInput(Path file, ModelFormat format) {
}
