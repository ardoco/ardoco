/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

class TreeSitterTypeScriptInterfaceExtractorTest {

    @Test
    void extractsInterfacesFromTypeScriptFiles() {
        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/edu/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "Displayable".equals(i.getName())));
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "Named".equals(i.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "displayName".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "getName".equals(f.getName())));
    }

    @Test
    void extractsNewlineSeparatedExportInterfacesWithOptionalProperties() {
        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/newlines/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        // Property name "abstract" is a keyword; tree-sitter may emit one ERROR node while still recovering the interface.
        Assertions.assertTrue(extractor.getParseErrorCount() <= 1, "Unexpected ERROR nodes: " + extractor.getParseErrorCount());
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "ReviewOptions".equals(i.getName())));
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "StoredReadingPosition".equals(i.getName())));
    }
}
