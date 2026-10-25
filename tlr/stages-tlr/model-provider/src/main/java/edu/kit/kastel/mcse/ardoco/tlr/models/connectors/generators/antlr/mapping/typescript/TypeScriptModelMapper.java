/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.ModelMapper;

/**
 * Responsible for mapping extracted elements from TypeScript to the Arcotl model.
 * Defines the CodeItemMapperCollection and elementRegistry to be used.
 */
public class TypeScriptModelMapper extends ModelMapper {

    public TypeScriptModelMapper(CodeItemRepository codeItemRepository, TypeScriptElementStorageRegistry elementRegistry) {
        super(codeItemRepository, new TypeScriptCodeItemMapperCollection(codeItemRepository, elementRegistry), elementRegistry);
    }
}
