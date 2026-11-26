/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

class TreeSitterCppEmptyDirectoryTest {

    @TempDir
    Path emptyDir;

    @Test
    void extractDirectoryWithNoCppFilesYieldsNoElements() throws IOException {
        Files.writeString(emptyDir.resolve("readme.txt"), "no c/c++ here");

        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        Assertions.assertDoesNotThrow(() -> extractor.extract(emptyDir.toString()));

        CppElementStorageRegistry registry = extractor.getElements();
        Assertions.assertTrue(registry.getClasses().isEmpty());
        Assertions.assertTrue(registry.getFunctions().isEmpty());
        Assertions.assertTrue(registry.getNamespaces().isEmpty());
        Assertions.assertTrue(registry.getVariables().isEmpty());
        Assertions.assertTrue(registry.getFiles().isEmpty());
        Assertions.assertEquals(0, extractor.getErrorNodeCount());
        Assertions.assertEquals(0, extractor.getParseMillis());
        Assertions.assertEquals(0, extractor.getWalkMillis());
    }
}
