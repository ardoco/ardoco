/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

class TreeSitterTypeScriptControlExtractorTest {

    @Test
    void extractsFunctionsMethodsAndNamedArrows() {
        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/edu/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "greet".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "formatName".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "constructor".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "helper".equals(f.getName())));

        Element greet = registry.getFunctions().stream().filter(f -> "greet".equals(f.getName())).findFirst().orElseThrow();
        Assertions.assertTrue(greet.getCalleeNames().contains("helper"));
    }
}
