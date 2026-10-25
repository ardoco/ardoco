/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers;

import java.util.SortedSet;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.InterfaceUnit;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.TypeScriptCodeItemMapperCollection;

/**
 * Responsible for mapping a TypeScript InterfaceElement to an InterfaceUnit.
 */
public class InterfaceMapper extends AbstractTypeScriptCodeItemMapper {

    public InterfaceMapper(CodeItemRepository codeItemRepository, TypeScriptCodeItemMapperCollection typeScriptCodeItemMappers,
            TypeScriptElementStorageRegistry elementRegistry) {
        super(codeItemRepository, typeScriptCodeItemMappers, elementRegistry);
    }

    @Override
    public boolean supports(Element element) {
        return this.elementRegistry.isInterfaceElement(element);
    }

    @Override
    public CodeItem buildCodeItem(Element element) {
        ElementIdentifier comparable = new ElementIdentifier(element.getName(), element.getPath(), Type.INTERFACE);
        return buildInterfaceUnit(comparable);
    }

    private InterfaceUnit buildInterfaceUnit(ElementIdentifier identifier) {
        Element interfaceElement = elementRegistry.getInterface(identifier);
        SortedSet<CodeItem> content = buildContent(identifier);

        InterfaceUnit interfaceUnit = new InterfaceUnit(codeItemRepository, interfaceElement.getName(), content, interfaceElement.getStartLine(),
                interfaceElement.getEndLine());
        interfaceUnit.setComment(interfaceElement.getComment());
        return interfaceUnit;
    }

}
