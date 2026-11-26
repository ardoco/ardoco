/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

class TreeSitterCppExtractorTest {
    @Test
    void executeCppExtractorForMinimalDirectoryTest() {
        String sourcePath = "src/test/resources/cpp/interface/edu/";
        CppExtractor cppExtractor = new CppExtractor(new CodeItemRepository(), sourcePath, CppExtractor.StructureBackend.TREE_SITTER);
        cppExtractor.extractModel();
        Assertions.assertInstanceOf(TreeSitterCppElementExtractor.class, cppExtractor.getElementExtractor());
        CppElementStorageRegistry manager = (CppElementStorageRegistry) cppExtractor.getElementExtractor().getElements();

        Assertions.assertEquals(9, manager.getVariables().size());
        Assertions.assertEquals(10, manager.getFunctions().size());
        Assertions.assertEquals(2, manager.getNamespaces().size());
        Assertions.assertEquals(5, manager.getClasses().size());
    }
}
