/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.serialization;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.CodeExtractor;

class TypeScriptCodeModelSerializationTest {

    @TempDir
    File tempDir;

    @Test
    void roundTripPreservesTypeScriptLanguage() throws IOException {
        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, "src/test/resources/typescript/interface/edu/");
        CodeModel original = extractor.extractModel();

        File acmFile = new File(tempDir, "codeModel.acm");
        extractor.writeOutCodeModel(original, acmFile);
        Assertions.assertTrue(Files.exists(acmFile.toPath()));

        CodeModel restored = CodeExtractor.readInCodeModel(acmFile, Metamodel.CODE_WITH_COMPILATION_UNITS);
        Assertions.assertNotNull(restored);
        Assertions.assertTrue(restored.getEndpoints()
                .stream()
                .filter(CodeCompilationUnit.class::isInstance)
                .map(CodeCompilationUnit.class::cast)
                .anyMatch(unit -> ProgrammingLanguage.TYPESCRIPT == unit.getLanguage()));
    }
}
