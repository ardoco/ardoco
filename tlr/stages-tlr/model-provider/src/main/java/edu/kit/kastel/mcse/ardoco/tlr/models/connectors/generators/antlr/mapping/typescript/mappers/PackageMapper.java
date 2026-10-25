/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers;

import java.util.SortedSet;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeModule;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodePackage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.PackageElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.CodeItemMapperCollection;

/**
 * Responsible for mapping a TypeScript PackageElement to a CodePackage.
 */
public class PackageMapper extends AbstractTypeScriptCodeItemMapper {

    public PackageMapper(CodeItemRepository repository, CodeItemMapperCollection typeScriptCodeItemMappers, TypeScriptElementStorageRegistry elementRegistry) {
        super(repository, typeScriptCodeItemMappers, elementRegistry);
    }

    @Override
    public CodeItem buildCodeItem(Element element) {
        ElementIdentifier comparable = new ElementIdentifier(element.getName(), element.getPath(), Type.PACKAGE);
        return buildCodePackage(comparable);
    }

    @Override
    public boolean supports(Element element) {
        return elementRegistry.isPackageElement(element);
    }

    private CodePackage buildCodePackage(ElementIdentifier identifier) {
        PackageElement packageElement = elementRegistry.getPackage(identifier);
        SortedSet<CodeItem> content = buildContent(identifier);

        CodePackage codePackage = new CodePackage(codeItemRepository, packageElement.getShortName(), content);
        codePackage.setComment(packageElement.getComment());
        for (CodeItem child : content) {
            if (child instanceof CodeModule childModule) {
                childModule.setParent(codePackage);
            }
        }
        return codePackage;
    }

}
