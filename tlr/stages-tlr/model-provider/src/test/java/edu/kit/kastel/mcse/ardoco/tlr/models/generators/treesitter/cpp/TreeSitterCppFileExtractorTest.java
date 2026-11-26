/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

/**
 * Same structural assertions as {@code CppFileExtractorTest}. Path values are relative to the
 * extract root ({@code .../edu/}), whereas ANTLR single-file tests embed the full resource path
 * via {@code CharStreams.fromPath}.
 */
class TreeSitterCppFileExtractorTest {
    private static final String SOURCE_ROOT = "src/test/resources/cpp/interface/edu/";

    @Test
    void fileExtractorMainCPPTest() {
        List<Element> files = filesNamed("main");
        Assertions.assertEquals(1, files.size());
        Assertions.assertEquals("main", files.getFirst().getName());
        Assertions.assertTrue(files.getFirst().getPath().replace('\\', '/').endsWith("src/main.cpp"));
        Assertions.assertNull(files.getFirst().getParentIdentifier());
    }

    @Test
    void fileExtractorEntitiesCPPTest() {
        List<Element> files = filesEndingWith("src/Entities.cpp");
        Assertions.assertEquals(1, files.size());
        Assertions.assertEquals("Entities", files.getFirst().getName());
        Assertions.assertTrue(files.getFirst().getPath().replace('\\', '/').endsWith("src/Entities.cpp"));
        Assertions.assertNull(files.getFirst().getParentIdentifier());
    }

    @Test
    void fileExtractorEntitiesHTest() {
        List<Element> files = filesEndingWith("include/Entities.h");
        Assertions.assertEquals(1, files.size());
        Assertions.assertEquals("Entities", files.getFirst().getName());
        Assertions.assertTrue(files.getFirst().getPath().replace('\\', '/').endsWith("include/Entities.h"));
        Assertions.assertNull(files.getFirst().getParentIdentifier());
    }

    private List<Element> filesNamed(String name) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<Element> filtered = new ArrayList<>();
        for (Element element : extractor.getElements().getFiles()) {
            if (name.equals(element.getName())) {
                filtered.add(element);
            }
        }
        return filtered;
    }

    private List<Element> filesEndingWith(String relativePath) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<Element> filtered = new ArrayList<>();
        for (Element element : extractor.getElements().getFiles()) {
            if (element.getPath().replace('\\', '/').endsWith(relativePath)) {
                filtered.add(element);
            }
        }
        return filtered;
    }
}
