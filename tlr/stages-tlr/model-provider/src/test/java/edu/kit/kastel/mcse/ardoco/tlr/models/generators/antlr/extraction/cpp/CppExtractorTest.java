/* Licensed under MIT 2025-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.extraction.cpp;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;

class CppExtractorTest {
    @Test
    void executeCppExtractorForMinimalDirectoryTest() {
        String sourcePath = "src/test/resources/cpp/interface/edu/";
        CppExtractor cppExtractor = buildCppExtractor(sourcePath);
        cppExtractor.extractModel();
        CppElementStorageRegistry manager = (CppElementStorageRegistry) cppExtractor.getElementExtractor().getElements();

        // Assertions
        Assertions.assertEquals(9, manager.getVariables().size());
        Assertions.assertEquals(10, manager.getFunctions().size());
        Assertions.assertEquals(2, manager.getNamespaces().size());
        Assertions.assertEquals(5, manager.getClasses().size());
    }

    private CppExtractor buildCppExtractor(String sourcePath) {
        CodeItemRepository repository = new CodeItemRepository();
        return new CppExtractor(repository, sourcePath, CppExtractor.StructureBackend.ANTLR);
    }

}
