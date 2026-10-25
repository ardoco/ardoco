/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.extraction.typescript;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

class TypeScriptClassExtractorTest {

    @Test
    void extractsClassesFromTypeScriptFiles() {
        TypeScriptElementExtractor extractor = new TypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/edu/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        List<ClassElement> classes = registry.getClasses();
        Assertions.assertTrue(classes.stream().anyMatch(c -> "ATsClass".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "BTsClass".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "Color".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "Logger".equals(c.getName())));
    }
}
