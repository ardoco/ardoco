/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

/**
 * Edge cases: elaborated/forward types must not become classes; nested-block locals match ANTLR.
 */
class TreeSitterCppEdgeCasesTest {
    private static final String EDGE_ROOT = "src/test/resources/cpp/treesitter-edge/";

    @Test
    void onlyRealClassAndStructDefinitionsAreStored() {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(EDGE_ROOT);
        CppElementStorageRegistry registry = extractor.getElements();

        List<String> cppClasses = classNamesIn(registry, "edge.cpp");
        Assertions.assertTrue(cppClasses.contains("RealClass"), "RealClass definition missing: " + cppClasses);
        Assertions.assertTrue(cppClasses.contains("RealStruct"), "RealStruct definition missing: " + cppClasses);
        Assertions.assertFalse(cppClasses.contains("ForwardOnly"), "Forward decl must not be a class: " + cppClasses);
        Assertions.assertFalse(cppClasses.contains("tm"), "Elaborated struct tm must not be a class: " + cppClasses);
        Assertions.assertFalse(cppClasses.contains("Node"), "Typedef struct Node must not be a class: " + cppClasses);
        Assertions.assertFalse(cppClasses.contains("stat"), "Parameter elaborated type must not be a class: " + cppClasses);
        Assertions.assertFalse(cppClasses.contains("ForwardUnion"), "Forward union must not be a class: " + cppClasses);
        Assertions.assertEquals(2, cppClasses.size(), "Only RealClass and RealStruct expected in edge.cpp: " + cppClasses);

        List<String> cClasses = classNamesIn(registry, "edge.c");
        Assertions.assertTrue(cClasses.contains("RealStruct"), "C RealStruct definition missing: " + cClasses);
        Assertions.assertFalse(cClasses.contains("ForwardOnly"), "C forward decl must not be a class: " + cClasses);
        Assertions.assertFalse(cClasses.contains("tm"), "C elaborated tm must not be a class: " + cClasses);
        Assertions.assertFalse(cClasses.contains("Node"), "C typedef Node must not be a class: " + cClasses);
        Assertions.assertFalse(cClasses.contains("stat"), "C parameter elaborated type must not be a class: " + cClasses);
        Assertions.assertEquals(1, cClasses.size(), "Only RealStruct expected in edge.c: " + cClasses);
    }

    @Test
    void nestedBlockLocalsMatchAntlr() {
        String sourcePath = EDGE_ROOT;
        CppElementStorageRegistry antlr = extractAntlr(sourcePath);
        CppElementStorageRegistry treeSitter = extractTreeSitter(sourcePath);

        List<String> antlrLocals = variableNamesIn(antlr, "edge.cpp", "demoLocals");
        List<String> tsLocals = variableNamesIn(treeSitter, "edge.cpp", "demoLocals");

        Assertions.assertTrue(antlrLocals.contains("topLevelLocal") || antlrLocals.stream().anyMatch(n -> n.contains("topLevelLocal")),
                "ANTLR should see top-level local: " + antlrLocals);
        Assertions.assertFalse(antlrLocals.stream().anyMatch(n -> n.contains("insideIf")), "ANTLR must not collect insideIf: " + antlrLocals);
        Assertions.assertFalse(antlrLocals.stream().anyMatch(n -> n.contains("insideFor")), "ANTLR must not collect insideFor: " + antlrLocals);

        Assertions.assertEquals(antlrLocals, tsLocals, "Tree-sitter locals must match ANTLR visitFunctionBody set");
    }

    @Test
    void outOfClassConstructorsHaveQualifiedNamesAndNamespaceParent() {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract("src/test/resources/cpp/interface/edu/");
        CppElementStorageRegistry registry = extractor.getElements();

        Assertions.assertTrue(hasFunction(registry, "src/Entities.cpp", "Car::Car", "Entities"));
        Assertions.assertTrue(hasFunction(registry, "src/Entities.cpp", "Person::Person", "Entities"));
        Assertions.assertTrue(hasFunction(registry, "src/Entities.cpp", "Garage::Mechanic::Mechanic", "Entities"));
        Assertions.assertTrue(hasFunction(registry, "src/Entities.cpp", "Child::Child", "Entities"));
        Assertions.assertTrue(hasFunction(registry, "src/Entities.cpp", "operator<<", "Entities"));
        Assertions.assertTrue(hasFunction(registry, "src/Entities.cpp", "Car::displayInfo", "Entities"));
    }

    @Test
    void functionNamesAreNameOnlyWithoutReturnTypeOrParameters() {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(EDGE_ROOT);
        CppElementStorageRegistry registry = extractor.getElements();

        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "Box::Box", "Names"));
        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "Box::~Box", "Names"));
        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "Box::pointerReturn", "Names"));
        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "Box::referenceReturn", "Names"));
        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "Box::value", "Names"));
        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "operator<<", "Names"));
        Assertions.assertTrue(hasFunction(registry, "function-names.cpp", "main", "Names"));

        List<Element> overloads = functionsNamed(registry, "function-names.cpp", "Box::overload");
        Assertions.assertEquals(2, overloads.size(), "Two overloads must remain separate elements: " + overloads);
        Assertions.assertNotEquals(overloads.get(0).getStartLine(), overloads.get(1).getStartLine());
        Assertions.assertTrue(overloads.stream().noneMatch(f -> f.getName().contains("*") || f.getName().contains("&") || f.getName().contains("(")));
        Assertions.assertTrue(functionsNamed(registry, "function-names.cpp", "Box::pointerReturn").stream()
                .noneMatch(f -> f.getName().startsWith("*") || f.getName().contains("(")));
        Assertions.assertTrue(functionsNamed(registry, "function-names.cpp", "Box::referenceReturn").stream()
                .noneMatch(f -> f.getName().startsWith("&") || f.getName().contains("const")));
    }

    private static List<String> classNamesIn(CppElementStorageRegistry registry, String pathSuffix) {
        List<String> names = new ArrayList<>();
        for (ClassElement element : registry.getClasses()) {
            if (element.getPath().replace('\\', '/').endsWith(pathSuffix)) {
                names.add(element.getName());
            }
        }
        return names;
    }

    private static List<String> variableNamesIn(CppElementStorageRegistry registry, String pathSuffix, String functionNameContains) {
        List<String> names = new ArrayList<>();
        for (VariableElement element : registry.getVariables()) {
            if (!element.getPath().replace('\\', '/').endsWith(pathSuffix)) {
                continue;
            }
            if (element.getParentIdentifier() == null || element.getParentIdentifier().name() == null) {
                continue;
            }
            if (!element.getParentIdentifier().name().contains(functionNameContains)) {
                continue;
            }
            names.add(element.getName());
        }
        names.sort(String::compareTo);
        return names;
    }

    private static boolean hasFunction(CppElementStorageRegistry registry, String pathSuffix, String name, String parentName) {
        return !functionsNamed(registry, pathSuffix, name).stream()
                .filter(f -> f.getParentIdentifier() != null && parentName.equals(f.getParentIdentifier().name()))
                .toList()
                .isEmpty();
    }

    private static List<Element> functionsNamed(CppElementStorageRegistry registry, String pathSuffix, String name) {
        List<Element> matches = new ArrayList<>();
        for (Element function : registry.getFunctions()) {
            if (function.getPath().replace('\\', '/').endsWith(pathSuffix) && name.equals(function.getName())) {
                matches.add(function);
            }
        }
        return matches;
    }

    private static CppElementStorageRegistry extractAntlr(String sourcePath) {
        CppExtractor extractor = new CppExtractor(new CodeItemRepository(), sourcePath, CppExtractor.StructureBackend.ANTLR);
        extractor.extractModel();
        return (CppElementStorageRegistry) extractor.getElementExtractor().getElements();
    }

    private static CppElementStorageRegistry extractTreeSitter(String sourcePath) {
        CppExtractor extractor = new CppExtractor(new CodeItemRepository(), sourcePath, CppExtractor.StructureBackend.TREE_SITTER);
        extractor.extractModel();
        return (CppElementStorageRegistry) extractor.getElementExtractor().getElements();
    }
}
