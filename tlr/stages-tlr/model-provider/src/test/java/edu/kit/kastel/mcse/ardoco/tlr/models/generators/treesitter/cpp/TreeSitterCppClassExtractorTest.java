/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

class TreeSitterCppClassExtractorTest {
    private static final String SOURCE_ROOT = "src/test/resources/cpp/interface/edu/";

    @Test
    void testCppClassExtractorMainCPPTest() {
        List<ClassElement> classes = classesIn("src/main.cpp");
        Assertions.assertEquals(0, classes.size());
    }

    @Test
    void testCppClassExtractorEntitiesCPPTest() {
        List<ClassElement> classes = classesIn("src/Entities.cpp");
        Assertions.assertEquals(0, classes.size());
    }

    @Test
    void testCppClassExtractorEntitiesHTest() {
        List<ClassElement> classes = classesIn("include/Entities.h");

        Assertions.assertEquals(5, classes.size());
        Assertions.assertEquals("Car", classes.get(0).getName());
        Assertions.assertEquals("Entities", classes.get(0).getParentIdentifier().name());
        Assertions.assertEquals(Type.NAMESPACE, classes.get(0).getParentIdentifier().type());
        Assertions.assertEquals("Person", classes.get(1).getName());
        Assertions.assertEquals("Entities", classes.get(1).getParentIdentifier().name());
        Assertions.assertEquals(Type.NAMESPACE, classes.get(1).getParentIdentifier().type());
        Assertions.assertEquals("Garage", classes.get(2).getName());
        Assertions.assertEquals("Entities", classes.get(2).getParentIdentifier().name());
        Assertions.assertEquals(Type.NAMESPACE, classes.get(2).getParentIdentifier().type());
        Assertions.assertEquals("Mechanic", classes.get(3).getName());
        Assertions.assertEquals("Garage", classes.get(3).getParentIdentifier().name());
        Assertions.assertEquals(Type.CLASS, classes.get(3).getParentIdentifier().type());
        Assertions.assertEquals("Child", classes.get(4).getName());
        Assertions.assertEquals("Entities", classes.get(4).getParentIdentifier().name());
        Assertions.assertEquals(Type.NAMESPACE, classes.get(4).getParentIdentifier().type());
        Assertions.assertEquals(1, classes.get(4).getInherits().size());
        Assertions.assertEquals("Person", classes.get(4).getInherits().get(0));
    }

    private List<ClassElement> classesIn(String relativePath) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<ClassElement> filtered = new ArrayList<>();
        for (ClassElement element : extractor.getElements().getClasses()) {
            if (element.getPath().replace('\\', '/').endsWith(relativePath)) {
                filtered.add(element);
            }
        }
        return filtered;
    }
}
