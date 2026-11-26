/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

class TreeSitterPythonEdgeCasesTest {

    private static final String EDGE = "src/test/resources/python/treesitter-edge/EdgeCases.py";

    @Test
    void parityDecoratorsNestedLambdasMatchWalrus() {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(EDGE);
        Python3ElementStorageRegistry registry = extractor.getElements();

        List<ClassElement> classes = registry.getClasses();
        Assertions.assertTrue(classes.stream().anyMatch(c -> "DecoratedClass".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "Local".equals(c.getName()) && c.getParentIdentifier().type() == Type.FUNCTION));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "GenericBox".equals(c.getName())));

        List<Element> functions = registry.getFunctions();
        Assertions.assertTrue(functions.stream().anyMatch(f -> "decorated_fn".equals(f.getName())));
        Assertions.assertTrue(functions.stream().anyMatch(f -> "nested".equals(f.getName()) && "outer".equals(f.getParentIdentifier().name())));
        Assertions.assertTrue(functions.stream().anyMatch(f -> "method".equals(f.getName()) && "Local".equals(f.getParentIdentifier().name())));
        Assertions.assertTrue(functions.stream().noneMatch(f -> f.getName().contains("lambda")));
        Assertions.assertTrue(functions.stream().noneMatch(f -> "inside_match".equals(f.getName())));
        Assertions.assertTrue(registry.getVariables().stream().noneMatch(v -> "n".equals(v.getName())));
        Assertions.assertEquals(0, extractor.getErrorNodeCount());
    }

    @Test
    void b1AsyncDefStoredAsFunction() {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(EDGE);
        List<Element> functions = extractor.getElements().getFunctions();
        Assertions.assertTrue(functions.stream().anyMatch(f -> "async_decorated".equals(f.getName())));
        Assertions.assertTrue(functions.stream().anyMatch(f -> "async_plain".equals(f.getName())));
        Assertions.assertEquals(2, extractor.getExtractedAsyncFunctions().size());
    }

    @Test
    void b2UnpackingStoresTargetsAsAny() {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(EDGE);
        List<VariableElement> vars = extractor.getElements().getVariables();
        Assertions.assertTrue(vars.stream()
                .anyMatch(v -> "a".equals(v.getName()) && "any".equals(v.getDataType()) && "unpack_mismatch".equals(v.getParentIdentifier().name())));
        Assertions.assertTrue(vars.stream()
                .anyMatch(v -> "b".equals(v.getName()) && "any".equals(v.getDataType()) && "unpack_mismatch".equals(v.getParentIdentifier().name())));
        Assertions.assertTrue(extractor.getUnpackingAsAnyVariableCount() >= 2);
    }

    @Test
    void b3AnnotatedAssignmentsAndClassFields() {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(EDGE);
        List<VariableElement> vars = extractor.getElements().getVariables();
        Assertions.assertTrue(vars.stream()
                .anyMatch(v -> "x".equals(v.getName()) && "int".equals(v.getDataType()) && "annotated_with_value".equals(v.getParentIdentifier().name())));
        Assertions.assertTrue(vars.stream()
                .anyMatch(v -> "id".equals(v.getName()) && "int".equals(v.getDataType()) && "AnnotatedFields".equals(v.getParentIdentifier().name())));
        Assertions.assertTrue(vars.stream()
                .anyMatch(v -> "name".equals(v.getName()) && "str".equals(v.getDataType()) && "AnnotatedFields".equals(v.getParentIdentifier().name())));
        Assertions.assertTrue(extractor.getAnnotatedAssignmentCount() >= 1);
        Assertions.assertTrue(extractor.getAnnotatedOnlyClassFieldCount() >= 2);
    }

    @Test
    void b4ModernSyntaxNoErrors() {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(EDGE);
        Assertions.assertEquals(0, extractor.getErrorNodeCount());
        Assertions.assertEquals(0, extractor.getFilesWithParseErrors());
        Assertions.assertTrue(extractor.getElements().getClasses().stream().anyMatch(c -> "GenericBox".equals(c.getName())));
        Assertions.assertTrue(extractor.getElements().getFunctions().stream().anyMatch(f -> "with_match".equals(f.getName())));
        Assertions.assertTrue(extractor.getElements().getFunctions().stream().anyMatch(f -> "with_walrus".equals(f.getName())));
        Assertions.assertTrue(extractor.getElements().getFunctions().stream().anyMatch(f -> "with_hints".equals(f.getName())));
    }

    @Test
    void b5ControlFlowStructure() {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(EDGE);
        var registry = extractor.getElements();
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "defined_inside_if".equals(f.getName())));
        Assertions.assertTrue(registry.getClasses().stream().anyMatch(c -> "ClassInsideIf".equals(c.getName())));
        Assertions.assertTrue(registry.getModules().getFirst().getImports().stream().anyMatch(i -> i.contains("OrderedDict") || i.contains("collections")));
        Assertions.assertTrue(registry.getModules().getFirst().getImports().stream().anyMatch(i -> i.contains("Any") || i.contains("typing")));
        Assertions.assertTrue(registry.getVariables().stream().noneMatch(v -> "skipped_var".equals(v.getName())));
        Assertions.assertTrue(extractor.getControlFlowImportCount() >= 2);
        Assertions.assertTrue(extractor.getControlFlowFunctionCount() >= 1);
        Assertions.assertTrue(extractor.getControlFlowClassCount() >= 1);
    }
}
