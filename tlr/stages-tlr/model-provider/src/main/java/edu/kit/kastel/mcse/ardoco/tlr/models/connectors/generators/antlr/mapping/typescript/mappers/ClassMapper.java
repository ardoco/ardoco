/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers;

import java.util.SortedSet;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.ClassUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.CodeItemMapperCollection;

/**
 * Responsible for mapping a TypeScript ClassElement to a ClassUnit.
 */
public class ClassMapper extends AbstractTypeScriptCodeItemMapper {

    public ClassMapper(CodeItemRepository repository, CodeItemMapperCollection typeScriptCodeItemMappers, TypeScriptElementStorageRegistry elementRegistry) {
        super(repository, typeScriptCodeItemMappers, elementRegistry);
    }

    @Override
    public CodeItem buildCodeItem(Element element) {
        ElementIdentifier comparable = new ElementIdentifier(element.getName(), element.getPath(), Type.CLASS);
        return buildClassUnit(comparable);
    }

    @Override
    public boolean supports(Element element) {
        return elementRegistry.isClassElement(element);
    }

    private ClassUnit buildClassUnit(ElementIdentifier identifier) {
        ClassElement classElement = elementRegistry.getClass(identifier);
        SortedSet<CodeItem> content = buildContent(identifier);

        ClassUnit classUnit = new ClassUnit(codeItemRepository, classElement.getName(), content, classElement.getStartLine(), classElement.getEndLine());
        classUnit.setComment(classElement.getComment());
        return classUnit;
    }

}
