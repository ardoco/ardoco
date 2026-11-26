/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

class TreeSitterCppVariableExtractorTest {
    private static final String SOURCE_ROOT = "src/test/resources/cpp/interface/edu/";

    @Test
    void variableExtractorMainCPPTest() {
        List<VariableElement> variables = variablesIn("src/main.cpp");

        Assertions.assertEquals(2, variables.size());
        Assertions.assertEquals("myCar", variables.getFirst().getName());
        Assertions.assertEquals("Entities::Car", variables.getFirst().getDataType());
        Assertions.assertEquals("main()", variables.getFirst().getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.getFirst().getParentIdentifier().type());
        Assertions.assertEquals("person", variables.get(1).getName());
        Assertions.assertEquals("Entities::Person", variables.get(1).getDataType());
        Assertions.assertEquals("main()", variables.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.FUNCTION, variables.get(1).getParentIdentifier().type());
    }

    @Test
    void variableExtractorEntitiesTest() {
        Assertions.assertEquals(0, variablesIn("src/Entities.cpp").size());
    }

    @Test
    void variableExtractorEntitiesHTest() {
        List<VariableElement> variables = variablesIn("include/Entities.h");

        Assertions.assertEquals(7, variables.size());
        Assertions.assertEquals("make", variables.getFirst().getName());
        Assertions.assertEquals("std::string", variables.getFirst().getDataType());
        Assertions.assertEquals("Car", variables.getFirst().getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.getFirst().getParentIdentifier().type());
        Assertions.assertEquals("model", variables.get(1).getName());
        Assertions.assertEquals("std::string", variables.get(1).getDataType());
        Assertions.assertEquals("Car", variables.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(1).getParentIdentifier().type());
        Assertions.assertEquals("year", variables.get(2).getName());
        Assertions.assertEquals("int", variables.get(2).getDataType());
        Assertions.assertEquals("Car", variables.get(2).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(2).getParentIdentifier().type());
        Assertions.assertEquals("name", variables.get(3).getName());
        Assertions.assertEquals("std::string", variables.get(3).getDataType());
        Assertions.assertEquals("Person", variables.get(3).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(3).getParentIdentifier().type());
        Assertions.assertEquals("age", variables.get(4).getName());
        Assertions.assertEquals("int", variables.get(4).getDataType());
        Assertions.assertEquals("Person", variables.get(4).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(4).getParentIdentifier().type());
        Assertions.assertEquals("*ownedCar", variables.get(5).getName());
        Assertions.assertEquals("Car", variables.get(5).getDataType());
        Assertions.assertEquals("Person", variables.get(5).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(5).getParentIdentifier().type());
        Assertions.assertEquals("mechanicName", variables.get(6).getName());
        Assertions.assertEquals("std::string", variables.get(6).getDataType());
        Assertions.assertEquals("Mechanic", variables.get(6).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, variables.get(6).getParentIdentifier().type());
    }

    private List<VariableElement> variablesIn(String relativePath) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<VariableElement> filtered = new ArrayList<>();
        for (VariableElement element : extractor.getElements().getVariables()) {
            if (element.getPath().replace('\\', '/').endsWith(relativePath)) {
                filtered.add(element);
            }
        }
        return filtered;
    }
}
