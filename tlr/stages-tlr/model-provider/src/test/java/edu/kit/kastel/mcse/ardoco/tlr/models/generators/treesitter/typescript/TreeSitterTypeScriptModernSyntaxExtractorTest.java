/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

class TreeSitterTypeScriptModernSyntaxExtractorTest {

    @Test
    void extractsModernTypeScriptSyntaxWithFewParseErrors() {
        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/modern/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertEquals(0, extractor.getParseErrorCount(), "Unexpected ERROR/MISSING nodes");
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "Config".equals(i.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "load".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "walk".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "accept".equals(f.getName())));
    }
}
