/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

class TreeSitterPythonModuleExtractorTest {
    private final String sourcePath = "src/test/resources/python/interface/edu/";

    @Test
    void testPyClassModuleExtraction() {
        String filePath = sourcePath + "APyClass.py";
        List<Element> modules = extractModuleElement(filePath);
        Assertions.assertEquals(1, modules.size());
        Assertions.assertEquals("APyClass", modules.get(0).getName());
        Assertions.assertEquals("src/test/resources/python/interface/edu/APyClass.py", modules.get(0).getPath());
        Assertions.assertEquals(Type.PACKAGE, modules.get(0).getParentIdentifier().type());
    }

    @Test
    void testOtherPyAbstractBaseClassModuleExtraction() {
        String filePath = sourcePath + "drei/OtherPyAbstractBaseClass.py";
        List<Element> modules = extractModuleElement(filePath);
        Assertions.assertEquals(1, modules.size());
        Assertions.assertEquals("OtherPyAbstractBaseClass", modules.get(0).getName());
        Assertions.assertEquals("src/test/resources/python/interface/edu/drei/OtherPyAbstractBaseClass.py", modules.get(0).getPath());
        Assertions.assertEquals(Type.PACKAGE, modules.get(0).getParentIdentifier().type());
    }

    private List<Element> extractModuleElement(String filePath) {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(filePath);
        return extractor.getElements().getModules();
    }
}
