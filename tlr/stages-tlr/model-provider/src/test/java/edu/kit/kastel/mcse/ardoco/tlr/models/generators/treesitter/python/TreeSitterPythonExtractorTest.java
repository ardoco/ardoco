/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3Extractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;

class TreeSitterPythonExtractorTest {

    @Test
    void executePython3ExtractorForMinimalDirectoryTest() {
        String sourcePath = "src/test/resources/python/interface/edu/";
        Python3Extractor python3Extractor = buildPython3Extractor(sourcePath);
        python3Extractor.extractModel();
        Python3ElementStorageRegistry manager = (Python3ElementStorageRegistry) python3Extractor.getElementExtractor().getElements();

        // B3: APyDataClass annotated-only fields (id, name, value) add 3 variables over ANTLR's 14.
        Assertions.assertEquals(17, manager.getVariables().size());
        Assertions.assertEquals(20, manager.getFunctions().size());
        Assertions.assertEquals(11, manager.getClasses().size());
        Assertions.assertEquals(9, manager.getModules().size());
    }

    private Python3Extractor buildPython3Extractor(String sourcePath) {
        CodeItemRepository repository = new CodeItemRepository();
        // Two-arg constructor defaults to TREE_SITTER.
        return new Python3Extractor(repository, sourcePath);
    }
}
