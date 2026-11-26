/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

class TreeSitterCppControlExtractorTest {
    private static final String SOURCE_ROOT = "src/test/resources/cpp/interface/edu/";

    @Test
    void controlExtractorMainCPPTest() {
        List<Element> controls = functionsIn("src/main.cpp");

        Assertions.assertEquals(1, controls.size());
        Assertions.assertEquals("main()", controls.getFirst().getName());
        Assertions.assertEquals("main", controls.getFirst().getParentIdentifier().name());
        Assertions.assertEquals(Type.FILE, controls.getFirst().getParentIdentifier().type());
    }

    @Test
    void controlExtractorEntitiesCPPTest() {
        List<Element> controls = functionsIn("src/Entities.cpp");
        Assertions.assertEquals(9, controls.size());
    }

    @Test
    void controlExtractorEntitiesHTest() {
        List<Element> controls = functionsIn("include/Entities.h");
        Assertions.assertEquals(0, controls.size());
    }

    private List<Element> functionsIn(String relativePath) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<Element> filtered = new ArrayList<>();
        for (Element element : extractor.getElements().getFunctions()) {
            if (element.getPath().replace('\\', '/').endsWith(relativePath)) {
                filtered.add(element);
            }
        }
        return filtered;
    }
}
