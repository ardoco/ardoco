/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

class TreeSitterPythonVariableExtractorTest {
    private final String sourcePath = "src/test/resources/python/interface/edu/";

    @Test
    void testPyAClassVariableExtractor() {
        String filePath = sourcePath + "APyClass.py";
        List<VariableElement> variables = extractVariablesFromFile(filePath);
        Assertions.assertEquals(10, variables.size());

        Assertions.assertEquals("class_variable", variables.get(0).getName());
        Assertions.assertEquals("str", variables.get(0).getDataType());
        Assertions.assertEquals("AClass", variables.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(0).getParentIdentifier().type());

        Assertions.assertEquals("self.name", variables.get(1).getName());
        Assertions.assertEquals("any", variables.get(1).getDataType());
        Assertions.assertEquals("__init__", variables.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(1).getParentIdentifier().type());

        Assertions.assertEquals("self.instance_variable", variables.get(2).getName());
        Assertions.assertEquals("str", variables.get(2).getDataType());
        Assertions.assertEquals("__init__", variables.get(2).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(2).getParentIdentifier().type());

        Assertions.assertEquals("class_variable", variables.get(3).getName());
        Assertions.assertEquals("str", variables.get(3).getDataType());
        Assertions.assertEquals("InnerClass1", variables.get(3).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(3).getParentIdentifier().type());

        Assertions.assertEquals("self.value", variables.get(4).getName());
        Assertions.assertEquals("any", variables.get(4).getDataType());
        Assertions.assertEquals("__init__", variables.get(4).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(4).getParentIdentifier().type());

        Assertions.assertEquals("self.instance_variable", variables.get(5).getName());
        Assertions.assertEquals("str", variables.get(5).getDataType());
        Assertions.assertEquals("__init__", variables.get(5).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(5).getParentIdentifier().type());

        Assertions.assertEquals("class_variable", variables.get(6).getName());
        Assertions.assertEquals("str", variables.get(6).getDataType());
        Assertions.assertEquals("InnerClass2", variables.get(6).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(6).getParentIdentifier().type());

        Assertions.assertEquals("self.value", variables.get(7).getName());
        Assertions.assertEquals("any", variables.get(7).getDataType());
        Assertions.assertEquals("__init__", variables.get(7).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(7).getParentIdentifier().type());

        Assertions.assertEquals("self.instance_variable", variables.get(8).getName());
        Assertions.assertEquals("str", variables.get(8).getDataType());
        Assertions.assertEquals("__init__", variables.get(8).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(8).getParentIdentifier().type());

        Assertions.assertEquals("class_variable", variables.get(9).getName());
        Assertions.assertEquals("str", variables.get(9).getDataType());
        Assertions.assertEquals("BClass", variables.get(9).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(9).getParentIdentifier().type());
    }

    private List<VariableElement> extractVariablesFromFile(String filePath) {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(filePath);
        return extractor.getElements().getVariables();
    }
}
