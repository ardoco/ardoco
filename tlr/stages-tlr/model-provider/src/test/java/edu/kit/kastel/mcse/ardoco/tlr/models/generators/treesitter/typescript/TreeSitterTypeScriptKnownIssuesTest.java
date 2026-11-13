/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

/**
 * Documents known tree-sitter-typescript 0.23.2 grammar limitations.
 */
class TreeSitterTypeScriptKnownIssuesTest {

    @Test
    void abstractPropertyStillExtractsInterfaceWithErrorNode() {
        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/known-issues/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "PaperMeta".equals(i.getName())),
                "PaperMeta interface should still be recovered");
        Assertions.assertTrue(extractor.getErrorNodeCount() > 0,
                "Expected ERROR node(s) for property name 'abstract' (tree-sitter-typescript 0.23.2 limitation)");
    }
}
