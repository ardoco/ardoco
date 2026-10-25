/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.mappers;

import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;

class TypeScriptModelMapperTest {

    @Test
    void testTypeScriptModelMapper() {
        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, "src/test/resources/typescript/interface/edu/");
        CodeModel codeModel = extractor.extractModel();

        Assertions.assertFalse(codeModel.getAllPackages().isEmpty());
        Assertions.assertTrue(allCompilationUnits(codeModel).anyMatch(u -> ProgrammingLanguage.TYPESCRIPT == u.getLanguage()));
    }

    @Test
    void importsArePopulatedOnCompilationUnits() {
        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, "src/test/resources/typescript/interface/edu/");
        CodeModel codeModel = extractor.extractModel();

        CodeCompilationUnit classUnit = allCompilationUnits(codeModel).filter(u -> "ATsClass".equals(u.getName())).findFirst().orElseThrow();
        Assertions.assertTrue(classUnit.getImportedModuleNames().stream().anyMatch(i -> i.contains("./util/Logger")));
        Assertions.assertTrue(classUnit.getImportedModuleNames().stream().anyMatch(i -> i.contains("./ATsInterface")));
    }

    @Test
    void compilationUnitsHaveParentPackage() {
        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, "src/test/resources/typescript/interface/edu/");
        CodeModel codeModel = extractor.extractModel();

        Assertions.assertFalse(allCompilationUnits(codeModel).findAny().isEmpty());
        Assertions.assertTrue(allCompilationUnits(codeModel).allMatch(CodeCompilationUnit::hasParent));
    }

    private static Stream<CodeCompilationUnit> allCompilationUnits(CodeModel codeModel) {
        return codeModel.getEndpoints().stream().filter(CodeCompilationUnit.class::isInstance).map(CodeCompilationUnit.class::cast);
    }
}
