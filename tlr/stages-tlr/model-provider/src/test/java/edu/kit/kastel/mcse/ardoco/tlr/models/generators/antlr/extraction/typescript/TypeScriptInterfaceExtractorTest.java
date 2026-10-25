/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.extraction.typescript;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

class TypeScriptInterfaceExtractorTest {

    @Test
    void extractsInterfacesFromTypeScriptFiles() {
        TypeScriptElementExtractor extractor = new TypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/edu/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "Displayable".equals(i.getName())));
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "Named".equals(i.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "displayName".equals(f.getName())));
        Assertions.assertTrue(registry.getFunctions().stream().anyMatch(f -> "getName".equals(f.getName())));
    }

    @Test
    void extractsNewlineSeparatedExportInterfacesWithOptionalProperties() {
        TypeScriptElementExtractor extractor = new TypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/newlines/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        Assertions.assertEquals(0, extractor.getParseErrorCount(), "Expected fixture interfaces to parse cleanly");
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "ReviewOptions".equals(i.getName())));
        Assertions.assertTrue(registry.getInterfaces().stream().anyMatch(i -> "StoredReadingPosition".equals(i.getName())));
    }
}
