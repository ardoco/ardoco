/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

/**
 * Doc / line comments must attach to the same elements as the ANTLR backend.
 */
class TreeSitterTypeScriptCommentExtractorTest {

    private static final String FIXTURE_ROOT = "src/test/resources/typescript/comments/";

    @Test
    void commentsMatchAntlrAttachmentsOnFixture() {
        TypeScriptElementStorageRegistry antlr = extract(TypeScriptExtractor.StructureBackend.ANTLR);
        TypeScriptElementStorageRegistry treesitter = extract(TypeScriptExtractor.StructureBackend.TREE_SITTER);

        Assertions.assertEquals("Docs for standalone function.", commentOfFunction(antlr, "greet", "Comments"));
        Assertions.assertEquals("Docs for Greeter interface.", commentOf(antlr.getInterfaces(), "Greeter"));
        Assertions.assertEquals("Docs for interface method.", commentOfFunction(antlr, "greet", "Greeter"));
        Assertions.assertEquals("Docs for Person class.", commentOf(antlr.getClasses(), "Person"));
        Assertions.assertEquals("Docs for class method.", commentOfFunction(antlr, "sayHello", "Person"));
        Assertions.assertEquals("Line comment for arrow helper", commentOfFunction(antlr, "arrowHelper", "Comments"));

        Assertions.assertEquals(commentOfFunction(antlr, "greet", "Comments"), commentOfFunction(treesitter, "greet", "Comments"));
        Assertions.assertEquals(commentOf(antlr.getInterfaces(), "Greeter"), commentOf(treesitter.getInterfaces(), "Greeter"));
        Assertions.assertEquals(commentOfFunction(antlr, "greet", "Greeter"), commentOfFunction(treesitter, "greet", "Greeter"));
        Assertions.assertEquals(commentOf(antlr.getClasses(), "Person"), commentOf(treesitter.getClasses(), "Person"));
        Assertions.assertEquals(commentOfFunction(antlr, "sayHello", "Person"), commentOfFunction(treesitter, "sayHello", "Person"));
        Assertions.assertEquals(commentOfFunction(antlr, "arrowHelper", "Comments"), commentOfFunction(treesitter, "arrowHelper", "Comments"));
    }

    private static TypeScriptElementStorageRegistry extract(TypeScriptExtractor.StructureBackend backend) {
        TypeScriptExtractor extractor = new TypeScriptExtractor(new CodeItemRepository(), FIXTURE_ROOT, backend);
        extractor.extractModel();
        if (backend == TypeScriptExtractor.StructureBackend.TREE_SITTER) {
            return ((TreeSitterTypeScriptElementExtractor) extractor.getElementExtractor()).getElements();
        }
        return ((TypeScriptElementExtractor) extractor.getElementExtractor()).getElements();
    }

    private static String commentOfFunction(TypeScriptElementStorageRegistry registry, String name, String parentName) {
        for (Element function : registry.getFunctions()) {
            if (!name.equals(function.getName())) {
                continue;
            }
            String parent = function.getParentIdentifier() == null ? "" : function.getParentIdentifier().name();
            if (parentName.equals(parent)) {
                return Objects.requireNonNullElse(function.getComment(), "");
            }
        }
        Assertions.fail("Missing function " + parentName + "." + name);
        return "";
    }

    private static String commentOf(List<? extends Element> elements, String name) {
        for (Element element : elements) {
            if (name.equals(element.getName())) {
                return Objects.requireNonNullElse(element.getComment(), "");
            }
        }
        Assertions.fail("Missing element " + name);
        return "";
    }
}
