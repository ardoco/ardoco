/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers;

import java.util.List;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.AbstractCodeItemMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.CodeItemMapperCollection;

/**
 * A collection of CodeItem mappers that can be used to build CodeItems from extracted TypeScript Elements.
 */
public abstract class AbstractTypeScriptCodeItemMapper extends AbstractCodeItemMapper {
    protected final TypeScriptElementStorageRegistry elementRegistry;
    private static final ProgrammingLanguage programmingLanguage = ProgrammingLanguage.TYPESCRIPT;

    protected AbstractTypeScriptCodeItemMapper(CodeItemRepository repository, CodeItemMapperCollection typeScriptCodeItemMappers,
            TypeScriptElementStorageRegistry elementRegistry) {
        super(repository, typeScriptCodeItemMappers, programmingLanguage);
        this.elementRegistry = elementRegistry;
    }

    @Override
    protected List<Element> getContentOfIdentifier(ElementIdentifier identifier) {
        return elementRegistry.getContentOfIdentifier(identifier);
    }

}
