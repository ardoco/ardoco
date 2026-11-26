/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3Extractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;

class TreeSitterPythonEmptyDirectoryTest {

    @TempDir
    Path emptyDir;

    @Test
    void emptyDirectoryYieldsEmptyRegistry() throws IOException {
        Files.createDirectories(emptyDir);
        // Two-arg constructor defaults to TREE_SITTER.
        Python3Extractor extractor = new Python3Extractor(new CodeItemRepository(), emptyDir.toString());
        extractor.extractModel();
        Python3ElementStorageRegistry registry = (Python3ElementStorageRegistry) extractor.getElementExtractor().getElements();
        Assertions.assertTrue(registry.getModules().isEmpty());
        Assertions.assertTrue(registry.getClasses().isEmpty());
        Assertions.assertTrue(registry.getFunctions().isEmpty());
        Assertions.assertTrue(registry.getVariables().isEmpty());
        Assertions.assertTrue(registry.getPackages().isEmpty());
    }
}
