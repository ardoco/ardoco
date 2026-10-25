/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.extraction.typescript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

class TypeScriptModernSyntaxExtractorTest {

    @Test
    void extractsModernTypeScriptSyntaxWithFewParseErrors() {
        TypeScriptElementExtractor extractor = new TypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/modern/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertEquals(0, extractor.getParseErrorCount(), "Unexpected parse errors: " + extractor.getParseErrorMessages());
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "Config".equals(i.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "load".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "walk".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "accept".equals(f.getName())));
    }
}
