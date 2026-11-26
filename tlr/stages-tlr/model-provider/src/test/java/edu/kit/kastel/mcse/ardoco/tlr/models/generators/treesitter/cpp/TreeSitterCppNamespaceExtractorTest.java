/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

class TreeSitterCppNamespaceExtractorTest {
    private static final String SOURCE_ROOT = "src/test/resources/cpp/interface/edu/";

    @Test
    void namespaceExtractorMainCPPTest() {
        Assertions.assertEquals(0, namespacesIn("src/main.cpp").size());
    }

    @Test
    void namespaceExtractorEntitiesCPPTest() {
        List<Element> namespaces = namespacesIn("src/Entities.cpp");
        Assertions.assertEquals(1, namespaces.size());
        Assertions.assertEquals("Entities", namespaces.getFirst().getName());
        Assertions.assertTrue(namespaces.getFirst().getPath().replace('\\', '/').endsWith("src/Entities.cpp"));
        Assertions.assertEquals("Entities", namespaces.getFirst().getParentIdentifier().name());
        Assertions.assertEquals(Type.FILE, namespaces.getFirst().getParentIdentifier().type());
        Assertions.assertTrue(namespaces.getFirst().getParentIdentifier().path().replace('\\', '/').endsWith("src/Entities.cpp"));
    }

    @Test
    void namespaceExtractorEntitiesHTest() {
        List<Element> namespaces = namespacesIn("include/Entities.h");
        Assertions.assertEquals(1, namespaces.size());
        Assertions.assertEquals("Entities", namespaces.getFirst().getName());
        Assertions.assertTrue(namespaces.getFirst().getPath().replace('\\', '/').endsWith("include/Entities.h"));
        Assertions.assertEquals("Entities", namespaces.getFirst().getParentIdentifier().name());
        Assertions.assertEquals(Type.FILE, namespaces.getFirst().getParentIdentifier().type());
        Assertions.assertTrue(namespaces.getFirst().getParentIdentifier().path().replace('\\', '/').endsWith("include/Entities.h"));
    }

    private List<Element> namespacesIn(String relativePath) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<Element> filtered = new ArrayList<>();
        for (Element element : extractor.getElements().getNamespaces()) {
            if (element.getPath().replace('\\', '/').endsWith(relativePath)) {
                filtered.add(element);
            }
        }
        return filtered;
    }
}
