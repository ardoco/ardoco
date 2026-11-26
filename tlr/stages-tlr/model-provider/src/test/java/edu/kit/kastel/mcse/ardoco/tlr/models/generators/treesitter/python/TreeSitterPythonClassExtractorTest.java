/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

class TreeSitterPythonClassExtractorTest {
    private final String sourcePath = "src/test/resources/python/interface/edu/";

    @Test
    void testPyAClassPython3ExtractorTest() {
        String filePath = sourcePath + "APyClass.py";
        List<ClassElement> classes = extractClassElementsFromFile(filePath);

        Assertions.assertEquals(4, classes.size());

        Assertions.assertEquals("InnerClass1", classes.get(0).getName());
        Assertions.assertEquals(0, classes.get(0).getInherits().size());
        Assertions.assertEquals(0, classes.get(0).getInherits().size());
        Assertions.assertEquals("AClass", classes.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, classes.get(0).getParentIdentifier().type());

        Assertions.assertEquals("InnerClass2", classes.get(1).getName());
        Assertions.assertEquals(0, classes.get(1).getInherits().size());
        Assertions.assertEquals("AClass", classes.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, classes.get(1).getParentIdentifier().type());

        Assertions.assertEquals("AClass", classes.get(2).getName());
        Assertions.assertEquals(0, classes.get(2).getInherits().size());
        Assertions.assertEquals("APyClass", classes.get(2).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, classes.get(2).getParentIdentifier().type());

        Assertions.assertEquals("BClass", classes.get(3).getName());
        Assertions.assertEquals(0, classes.get(3).getInherits().size());
        Assertions.assertEquals("APyClass", classes.get(3).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, classes.get(3).getParentIdentifier().type());
    }

    @Test
    void testPyEnumPython3ExtractorTest() {
        String filePath = sourcePath + "APyEnum.py";
        List<ClassElement> classes = extractClassElementsFromFile(filePath);

        Assertions.assertEquals(1, classes.size());

        Assertions.assertEquals("APyEnum", classes.get(0).getName());
        Assertions.assertEquals(1, classes.get(0).getInherits().size());
        Assertions.assertEquals("Enum", classes.get(0).getInherits().get(0));
        Assertions.assertEquals("APyEnum", classes.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, classes.get(0).getParentIdentifier().type());
    }

    @Test
    void testPyMetaclassPython3ExtractorTest() {
        String filePath = sourcePath + "APyMetaclass.py";
        List<ClassElement> classes = extractClassElementsFromFile(filePath);

        Assertions.assertEquals(1, classes.size());

        Assertions.assertEquals("APyMetaclass", classes.get(0).getName());
        Assertions.assertEquals(1, classes.get(0).getInherits().size());
        Assertions.assertEquals("type", classes.get(0).getInherits().get(0));
        Assertions.assertEquals("APyMetaclass", classes.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, classes.get(0).getParentIdentifier().type());
    }

    @Test
    void testPyDataClassPython3ExtractorTest() {
        String filePath = sourcePath + "APyDataClass.py";
        List<ClassElement> classes = extractClassElementsFromFile(filePath);

        Assertions.assertEquals(1, classes.size());

        Assertions.assertEquals("APyDataclass", classes.get(0).getName());
        Assertions.assertEquals(0, classes.get(0).getInherits().size());
        Assertions.assertEquals("APyDataClass", classes.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.MODULE, classes.get(0).getParentIdentifier().type());
    }

    @Test
    void testPyModulePython3ExtractorTest() {
        String filePath = sourcePath + "APyModule.py";
        List<ClassElement> classes = extractClassElementsFromFile(filePath);
        Assertions.assertEquals(0, classes.size());
    }

    private List<ClassElement> extractClassElementsFromFile(String filePath) {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(filePath);
        return extractor.getElements().getClasses();
    }
}
