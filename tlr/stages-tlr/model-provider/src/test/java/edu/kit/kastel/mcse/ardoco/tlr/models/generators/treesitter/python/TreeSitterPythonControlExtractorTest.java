/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

class TreeSitterPythonControlExtractorTest {
    private final String sourcePath = "src/test/resources/python/interface/edu/";

    @Test
    void testPyAClassControlExtractor() {
        String filePath = sourcePath + "APyClass.py";
        List<Element> controls = extractBasicElementsFromFile(filePath);
        Assertions.assertEquals(6, controls.size());

        Assertions.assertEquals("__init__", controls.get(0).getName());
        Assertions.assertEquals("AClass", controls.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(0).getParentIdentifier().type());

        Assertions.assertEquals("display_name", controls.get(1).getName());
        Assertions.assertEquals("AClass", controls.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(1).getParentIdentifier().type());

        Assertions.assertEquals("__init__", controls.get(2).getName());
        Assertions.assertEquals("InnerClass1", controls.get(2).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(2).getParentIdentifier().type());

        Assertions.assertEquals("display_value", controls.get(3).getName());
        Assertions.assertEquals("InnerClass1", controls.get(3).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(3).getParentIdentifier().type());

        Assertions.assertEquals("__init__", controls.get(4).getName());
        Assertions.assertEquals("InnerClass2", controls.get(4).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(4).getParentIdentifier().type());

        Assertions.assertEquals("display_value", controls.get(5).getName());
        Assertions.assertEquals("InnerClass2", controls.get(5).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(5).getParentIdentifier().type());
    }

    @Test
    void testPyModuleControlExtractor() {
        String filePath = sourcePath + "APyModule.py";
        List<Element> controls = extractBasicElementsFromFile(filePath);
        Assertions.assertEquals(3, controls.size());

        Assertions.assertEquals("greet", controls.get(0).getName());
        Assertions.assertEquals("APyModule", controls.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, controls.get(0).getParentIdentifier().type());

        Assertions.assertEquals("add", controls.get(1).getName());
        Assertions.assertEquals("APyModule", controls.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, controls.get(1).getParentIdentifier().type());

        Assertions.assertEquals("subtract", controls.get(2).getName());
        Assertions.assertEquals("APyModule", controls.get(2).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, controls.get(2).getParentIdentifier().type());
    }

    @Test
    void testPyMetaclassExtractor() {
        String filePath = sourcePath + "APyMetaclass.py";
        List<Element> controls = extractBasicElementsFromFile(filePath);
        Assertions.assertEquals(2, controls.size());

        Assertions.assertEquals("__new__", controls.get(0).getName());
        Assertions.assertEquals("APyMetaclass", controls.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(0).getParentIdentifier().type());

        Assertions.assertEquals("__init__", controls.get(1).getName());
        Assertions.assertEquals("APyMetaclass", controls.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, controls.get(1).getParentIdentifier().type());
    }

    @Test
    void testPyEnumControlExtractor() {
        String filePath = sourcePath + "APyEnum.py";
        List<Element> controls = extractBasicElementsFromFile(filePath);
        Assertions.assertEquals(0, controls.size());
    }

    @Test
    void testCalleeNamesExtracted() {
        String filePath = sourcePath + "APyModuleWithCalls.py";
        List<Element> controls = extractBasicElementsFromFile(filePath);
        Assertions.assertEquals(3, controls.size());

        Element caller = controls.stream().filter(e -> "caller".equals(e.getName())).findFirst().orElseThrow();
        Assertions.assertTrue(caller.getCalleeNames().contains("helper"));
        Assertions.assertTrue(caller.getCalleeNames().contains("TestClass"));
        Assertions.assertTrue(caller.getCalleeNames().contains("method"));

        Element helper = controls.stream().filter(e -> "helper".equals(e.getName())).findFirst().orElseThrow();
        Assertions.assertTrue(helper.getCalleeNames().isEmpty());
    }

    private List<Element> extractBasicElementsFromFile(String filePath) {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(filePath);
        return extractor.getElements().getFunctions();
    }
}
