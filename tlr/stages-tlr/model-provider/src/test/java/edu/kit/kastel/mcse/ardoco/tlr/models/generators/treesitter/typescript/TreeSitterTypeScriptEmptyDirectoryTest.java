/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

class TreeSitterTypeScriptEmptyDirectoryTest {

    @TempDir
    Path emptyDir;

    @Test
    void extractDirectoryWithNoTypeScriptFilesYieldsNoElements() throws IOException {
        Files.writeString(emptyDir.resolve("readme.txt"), "no typescript here");

        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        Assertions.assertDoesNotThrow(() -> extractor.extract(emptyDir.toString()));

        TypeScriptElementStorageRegistry registry = extractor.getElements();
        Assertions.assertTrue(registry.getClasses().isEmpty());
        Assertions.assertTrue(registry.getInterfaces().isEmpty());
        Assertions.assertTrue(registry.getFunctions().isEmpty());
        Assertions.assertTrue(registry.getModules().isEmpty());
        Assertions.assertEquals(0, extractor.getErrorNodeCount());
        Assertions.assertEquals(0, extractor.getParseMillis());
        Assertions.assertEquals(0, extractor.getWalkMillis());
    }
}
