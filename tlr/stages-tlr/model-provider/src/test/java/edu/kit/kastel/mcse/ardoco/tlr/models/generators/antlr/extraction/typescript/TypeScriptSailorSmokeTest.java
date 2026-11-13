/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.extraction.typescript;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

/**
 * Smoke-tests ANTLR TypeScript extraction against SaiLoR when {@code SAILOR_SRC} is set.
 */
class TypeScriptSailorSmokeTest {

    private static final String SAILOR_SRC_ENV = "SAILOR_SRC";

    @Test
    @Timeout(value = 25, unit = TimeUnit.MINUTES)
    @EnabledIfEnvironmentVariable(named = SAILOR_SRC_ENV, matches = ".+")
    void extractSailorTypeScriptSources() {
        String sailorSrc = Environment.getEnv(SAILOR_SRC_ENV);
        Assertions.assertNotNull(sailorSrc);
        Path sailorPath = Path.of(sailorSrc);
        Assertions.assertTrue(Files.isDirectory(sailorPath), "SAILOR_SRC is not a directory: " + sailorSrc);

        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, sailorPath.toString(), TypeScriptExtractor.StructureBackend.ANTLR);
        CodeModel codeModel = extractor.extractModel();
        TypeScriptElementExtractor elementExtractor = (TypeScriptElementExtractor) extractor.getElementExtractor();
        TypeScriptElementStorageRegistry registry = elementExtractor.getElements();

        long typeScriptUnits = codeModel.getEndpoints()
                .stream()
                .filter(CodeCompilationUnit.class::isInstance)
                .map(CodeCompilationUnit.class::cast)
                .filter(unit -> ProgrammingLanguage.TYPESCRIPT == unit.getLanguage())
                .count();
        long unitsWithContent = codeModel.getEndpoints()
                .stream()
                .filter(CodeCompilationUnit.class::isInstance)
                .map(CodeCompilationUnit.class::cast)
                .filter(unit -> !unit.getContent().isEmpty())
                .count();

        int extractedClasses = registry.getClasses().size();
        int extractedInterfaces = registry.getInterfaces().size();
        int extractedFunctions = registry.getFunctions().size();
        int parseErrors = elementExtractor.getParseErrorCount();
        int filesWithParseErrors = elementExtractor.getFilesWithParseErrors();
        double filesWithErrorRatio = typeScriptUnits == 0 ? 1.0 : (double) filesWithParseErrors / typeScriptUnits;

        System.out.println("SaiLoR ANTLR smoke test quality:");
        System.out.println("  typescriptCompilationUnits=" + typeScriptUnits);
        System.out.println("  unitsWithContent=" + unitsWithContent);
        System.out.println("  extractedClasses=" + extractedClasses);
        System.out.println("  extractedInterfaces=" + extractedInterfaces);
        System.out.println("  extractedFunctions=" + extractedFunctions);
        System.out.println("  parseErrors=" + parseErrors);
        System.out.println("  filesWithParseErrors=" + filesWithParseErrors);
        System.out.println("  filesWithErrorRatio=" + String.format("%.2f", filesWithErrorRatio));

        var topErrors = elementExtractor.getParseErrorMessages().stream().map(msg -> {
            int sp = msg.indexOf(' ');
            String body = sp >= 0 ? msg.substring(sp + 1) : msg;
            return body.length() > 140 ? body.substring(0, 140) : body;
        })
                .collect(java.util.stream.Collectors.groupingBy(s -> s, java.util.stream.Collectors.counting()))
                .entrySet()
                .stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(20)
                .toList();
        for (var entry : topErrors) {
            System.out.println("  err[" + entry.getValue() + "] " + entry.getKey());
        }

        Assertions.assertTrue(typeScriptUnits > 40, "Expected many TypeScript compilation units, got " + typeScriptUnits);
        Assertions.assertFalse(codeModel.getAllPackages().isEmpty(), "Expected packages from SaiLoR directory structure");
        Assertions.assertTrue(unitsWithContent > typeScriptUnits * 0.35,
                "Too many empty compilation units; parser likely lost most structure. unitsWithContent=" + unitsWithContent + " typeScriptUnits=" + typeScriptUnits);
        Assertions.assertTrue(extractedClasses >= 1, "Expected at least a class, got " + extractedClasses);
        Assertions.assertTrue(extractedInterfaces > 40, "Expected many interfaces after grammar fixes, got " + extractedInterfaces);
        Assertions.assertTrue(extractedFunctions > 200, "Expected many extracted functions/methods, got " + extractedFunctions);
        Assertions.assertTrue(filesWithErrorRatio < 0.55, "Too many files still produce parser errors: " + filesWithParseErrors + "/" + typeScriptUnits);
        Assertions.assertTrue(parseErrors < 400, "Parser error count still too high: " + parseErrors);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = SAILOR_SRC_ENV, matches = ".+")
    void sailorContainsTsAndTsxFiles() throws Exception {
        String sailorSrc = Environment.getEnv(SAILOR_SRC_ENV);
        Assertions.assertNotNull(sailorSrc);
        Path sailorPath = Path.of(sailorSrc);
        Assertions.assertTrue(Files.isDirectory(sailorPath), "SAILOR_SRC is not a directory: " + sailorSrc);

        long tsCount;
        long tsxCount;
        try (Stream<Path> files = Files.walk(sailorPath)) {
            tsCount = files.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".ts")).filter(p -> !p.toString().endsWith(".d.ts")).count();
        }
        try (Stream<Path> files = Files.walk(sailorPath)) {
            tsxCount = files.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".tsx")).count();
        }

        Assertions.assertTrue(tsCount > 0, "Expected .ts files in SaiLoR/src");
        Assertions.assertTrue(tsxCount > 0, "Expected .tsx files in SaiLoR/src (currently deferred by extractor)");
        System.out.println("SaiLoR/src file counts: ts=" + tsCount + " tsx=" + tsxCount);
    }
}
