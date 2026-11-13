/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

class TreeSitterTypeScriptClassExtractorTest {

    @Test
    void extractsClassesFromTypeScriptFiles() {
        TreeSitterTypeScriptElementExtractor extractor = new TreeSitterTypeScriptElementExtractor();
        extractor.extract("src/test/resources/typescript/interface/edu/");
        TypeScriptElementStorageRegistry registry = extractor.getElements();

        List<ClassElement> classes = registry.getClasses();
        Assertions.assertTrue(classes.stream().anyMatch(c -> "ATsClass".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "BTsClass".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "Color".equals(c.getName())));
        Assertions.assertTrue(classes.stream().anyMatch(c -> "Logger".equals(c.getName())));
    }
}
