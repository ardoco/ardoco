/* Licensed under MIT 2025-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.cpp.mappers;

import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.ClassUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.cpp.CppCodeItemMapperCollection;

/**
 * Responsible for mapping a C++ ClassElement to a ClassUnit.
 */
public class ClassMapper extends AbstractCppCodeItemMapper {

    public ClassMapper(CodeItemRepository codeItemRepository, CppCodeItemMapperCollection cppCodeItemMappers, CppElementStorageRegistry elementRegistry) {
        super(codeItemRepository, cppCodeItemMappers, elementRegistry);
    }

    @Override
    public CodeItem buildCodeItem(Element element) {
        ElementIdentifier comparable = new ElementIdentifier(element.getName(), element.getPath(), Type.CLASS);
        return buildClassUnit(comparable);
    }

    @Override
    public boolean supports(Element element) {
        return this.elementRegistry.isClassElement(element);
    }

    private CodeItem buildClassUnit(ElementIdentifier identifier) {
        ClassElement classElement = this.elementRegistry.getClass(identifier);
        // Skip self-ids: multiple anonymous structs can share name+path and would recurse forever.
        SortedSet<CodeItem> content = buildContentSkippingSelf(identifier);

        ClassUnit classUnit = new ClassUnit(this.codeItemRepository, classElement.getName(), content, classElement.getStartLine(), classElement.getEndLine());
        classUnit.setComment(classElement.getComment());
        return classUnit;
    }

    private SortedSet<CodeItem> buildContentSkippingSelf(ElementIdentifier identifier) {
        SortedSet<CodeItem> content = new TreeSet<>();
        List<Element> elements = getContentOfIdentifier(identifier);
        for (Element element : elements) {
            if (identifier.equals(element.getIdentifier())) {
                continue;
            }
            CodeItem codeItem = buildCodeItemFromStrategy(element);
            if (codeItem != null) {
                content.add(codeItem);
            }
        }
        return content;
    }

}
