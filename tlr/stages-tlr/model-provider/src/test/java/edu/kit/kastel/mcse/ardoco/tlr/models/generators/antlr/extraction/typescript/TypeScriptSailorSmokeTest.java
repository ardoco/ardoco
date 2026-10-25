/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.antlr.extraction.typescript;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

/**
 * Smoke-tests TypeScript extraction against the SaiLoR project when available locally.
 * Clone: https://github.com/Gram21/SaiLoR into D:/HIWI/SaiLoR
 * <p>
 * This test intentionally asserts structural extraction quality, not only "one compilation unit per file".
 * A file can still become a compilation unit even when large parts of it fail to parse.
 */
class TypeScriptSailorSmokeTest {

    private static final Path SAILOR_SRC = Path.of("D:/HIWI/SaiLoR/src");

    @Test
    @Timeout(value = 25, unit = TimeUnit.MINUTES)
    void extractSailorTypeScriptSources() {
        Assumptions.assumeTrue(Files.isDirectory(SAILOR_SRC), "SaiLoR sources not found at " + SAILOR_SRC);

        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, SAILOR_SRC.toString());
        CodeModel codeModel = extractor.extractModel();
        TypeScriptElementExtractor elementExtractor = (TypeScriptElementExtractor) extractor.getElementExtractor();
        TypeScriptElementStorageRegistry registry = elementExtractor.getElements();

        long typeScriptUnits = codeModel.getEndpoints().stream().filter(CodeCompilationUnit.class::isInstance).map(CodeCompilationUnit.class::cast).filter(
                unit -> ProgrammingLanguage.TYPESCRIPT == unit.getLanguage()).count();
        long unitsWithContent = codeModel.getEndpoints().stream().filter(CodeCompilationUnit.class::isInstance).map(CodeCompilationUnit.class::cast).filter(
                unit -> !unit.getContent().isEmpty()).count();

        int extractedClasses = registry.getClasses().size();
        int extractedInterfaces = registry.getInterfaces().size();
        int extractedFunctions = registry.getFunctions().size();
        int parseErrors = elementExtractor.getParseErrorCount();
        int filesWithParseErrors = elementExtractor.getFilesWithParseErrors();
        double filesWithErrorRatio = typeScriptUnits == 0 ? 1.0 : (double) filesWithParseErrors / typeScriptUnits;

        System.out.println("SaiLoR smoke test quality:");
        System.out.println("  typescriptCompilationUnits=" + typeScriptUnits);
        System.out.println("  unitsWithContent=" + unitsWithContent);
        System.out.println("  extractedClasses=" + extractedClasses);
        System.out.println("  extractedInterfaces=" + extractedInterfaces);
        System.out.println("  extractedFunctions=" + extractedFunctions);
        System.out.println("  parseErrors=" + parseErrors);
        System.out.println("  filesWithParseErrors=" + filesWithParseErrors);
        System.out.println("  filesWithErrorRatio=" + String.format("%.2f", filesWithErrorRatio));

        // Top error stems help track remaining grammar gaps without drowning the log.
        elementExtractor.getParseErrorMessages().stream().map(msg -> {
            // Messages look like "12:4 mismatched input 'X' expecting Y"
            int sp = msg.indexOf(' ');
            String body = sp >= 0 ? msg.substring(sp + 1) : msg;
            return body.length() > 140 ? body.substring(0, 140) : body;
        }).collect(java.util.stream.Collectors.groupingBy(s -> s, java.util.stream.Collectors.counting())).entrySet().stream().sorted(
                (a, b) -> Long.compare(b.getValue(), a.getValue())).limit(20).forEach(e -> System.out.println("  err[" + e.getValue() + "] " + e.getKey()));

        // Non-test .ts sources only (*.test.ts / *.spec.ts are skipped by the extractor).
        Assertions.assertTrue(typeScriptUnits > 40, "Expected many TypeScript compilation units, got " + typeScriptUnits);
        Assertions.assertFalse(codeModel.getAllPackages().isEmpty(), "Expected packages from SaiLoR directory structure");

        // Structural quality: do not accept "empty shells" created only because each file becomes a module.
        Assertions.assertTrue(unitsWithContent > typeScriptUnits * 0.35, "Too many empty compilation units; parser likely lost most structure. unitsWithContent="
                + unitsWithContent + " typeScriptUnits=" + typeScriptUnits);
        // SaiLoR app sources contain several classes, many interfaces, and hundreds of functions.
        Assertions.assertTrue(extractedClasses >= 1, "Expected at least a class, got " + extractedClasses);
        Assertions.assertTrue(extractedInterfaces > 40, "Expected many interfaces after grammar fixes, got " + extractedInterfaces);
        Assertions.assertTrue(extractedFunctions > 200, "Expected many extracted functions/methods, got " + extractedFunctions);

        // Parse health: timeouts skip a few pathological files; keep a soft quality gate.
        Assertions.assertTrue(filesWithErrorRatio < 0.55, "Too many files still produce parser errors: " + filesWithParseErrors + "/" + typeScriptUnits);
        Assertions.assertTrue(parseErrors < 400, "Parser error count still too high: " + parseErrors);
    }

    @Test
    void sailorContainsTsAndTsxFiles() throws Exception {
        Assumptions.assumeTrue(Files.isDirectory(SAILOR_SRC), "SaiLoR sources not found at " + SAILOR_SRC);

        long tsCount;
        long tsxCount;
        try (Stream<Path> files = Files.walk(SAILOR_SRC)) {
            tsCount = files.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".ts")).filter(p -> !p.toString().endsWith(".d.ts")).count();
        }
        try (Stream<Path> files = Files.walk(SAILOR_SRC)) {
            tsxCount = files.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".tsx")).count();
        }

        Assertions.assertTrue(tsCount > 0, "Expected .ts files in SaiLoR/src");
        Assertions.assertTrue(tsxCount > 0, "Expected .tsx files in SaiLoR/src (currently deferred by extractor)");
        System.out.println("SaiLoR/src file counts: ts=" + tsCount + " tsx=" + tsxCount);
    }
}
