/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ControlElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.TypeScriptCodeItemMapperCollection;

/**
 * A mapper for TypeScript functions and methods.
 */
public class FunctionMapper extends AbstractTypeScriptCodeItemMapper {

    public FunctionMapper(CodeItemRepository codeItemRepository, TypeScriptCodeItemMapperCollection typeScriptCodeItemMappers,
            TypeScriptElementStorageRegistry elementRegistry) {
        super(codeItemRepository, typeScriptCodeItemMappers, elementRegistry);
    }

    @Override
    public CodeItem buildCodeItem(Element element) {
        ElementIdentifier comparable = new ElementIdentifier(element.getName(), element.getPath(), Type.FUNCTION);
        return buildControlElement(comparable);
    }

    @Override
    public boolean supports(Element element) {
        return elementRegistry.isFunctionElement(element);
    }

    private CodeItem buildControlElement(ElementIdentifier identifier) {
        Element function = this.elementRegistry.getFunction(identifier);

        ControlElement controlElement = new ControlElement(codeItemRepository, function.getName(), function.getStartLine(), function.getEndLine(), function
                .getCalleeNames());
        controlElement.setComment(function.getComment());
        return controlElement;
    }

}
