/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.python3.Python3Lexer;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.python3.Python3Parser;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3CommentExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3Extractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor.ExtractedSymbol;

/**
 * Compares ANTLR and tree-sitter Python extraction on the same folder.
 * Requires {@code PY_SMOKE_SRC}. ANTLR is run file-by-file so failures do not abort the run.
 */
class TreeSitterPythonSmokeTest {

    private static final String PY_SMOKE_SRC_ENV = "PY_SMOKE_SRC";

    @Test
    @Timeout(value = 25, unit = TimeUnit.MINUTES)
    @EnabledIfEnvironmentVariable(named = PY_SMOKE_SRC_ENV, matches = ".+")
    void compareAntlrAndTreeSitter() throws Exception {
        String smokeSrc = Environment.getEnv(PY_SMOKE_SRC_ENV);
        Assertions.assertNotNull(smokeSrc, "PY_SMOKE_SRC must be set");
        Path smokePath = Path.of(smokeSrc);
        Assertions.assertTrue(Files.isDirectory(smokePath), "PY_SMOKE_SRC is not a directory: " + smokeSrc);

        long antlrStarted = System.nanoTime();
        AntlrFileByFileResult antlrResult = extractAntlrFileByFile(smokePath);
        long antlrMs = (System.nanoTime() - antlrStarted) / 1_000_000L;
        Python3ElementStorageRegistry antlrRegistry = antlrResult.registry();
        AntlrParseStats antlrParseStats = countAntlrParseErrors(smokePath);

        long tsStarted = System.nanoTime();
        CodeItemRepository tsRepo = new CodeItemRepository();
        Python3Extractor tsExtractor = new Python3Extractor(tsRepo, smokePath.toString(), Python3Extractor.StructureBackend.TREE_SITTER);
        CodeModel tsModel = tsExtractor.extractModel();
        long tsElapsedMs = (System.nanoTime() - tsStarted) / 1_000_000L;
        Assertions.assertInstanceOf(TreeSitterPythonElementExtractor.class, tsExtractor.getElementExtractor());
        TreeSitterPythonElementExtractor tsElementExtractor = (TreeSitterPythonElementExtractor) tsExtractor.getElementExtractor();
        Python3ElementStorageRegistry tsRegistry = tsElementExtractor.getElements();

        int antlrModules = antlrRegistry.getModules().size();
        int antlrWithContent = countModulesWithContent(antlrRegistry);
        int tsModules = tsRegistry.getModules().size();
        int tsWithContent = countModulesWithContent(tsRegistry);

        System.out.println("Python smoke comparison (PY_SMOKE_SRC=" + smokePath.toAbsolutePath() + "):");
        System.out.println("  ANTLR:      files=" + antlrModules + " filesWithContent=" + antlrWithContent + " packages=" + antlrRegistry.getPackages()
                .size() + " modules=" + antlrModules + " classes=" + antlrRegistry.getClasses().size() + " functions=" + antlrRegistry.getFunctions()
                        .size() + " variables=" + antlrRegistry.getVariables().size() + " failedFiles=" + antlrResult.failedFiles()
                                .size() + " parseErrors=" + antlrParseStats.errorCount() + " filesWithErrors=" + antlrParseStats
                                        .filesWithErrors() + " elapsedMs=" + antlrMs);
        System.out.println("  ANTLR failed files, count=" + antlrResult.failedFiles().size() + ":");
        for (String failure : antlrResult.failedFiles()) {
            System.out.println("    " + failure);
        }
        System.out.println("  Tree-sitter: files=" + tsModules + " filesWithContent=" + tsWithContent + " packages=" + tsRegistry.getPackages()
                .size() + " modules=" + tsModules + " classes=" + tsRegistry.getClasses().size() + " functions=" + tsRegistry.getFunctions()
                        .size() + " variables=" + tsRegistry.getVariables().size() + " ERROR nodes=" + tsElementExtractor
                                .getErrorNodeCount() + " filesWithErrors=" + tsElementExtractor.getFilesWithParseErrors() + " parseMs=" + tsElementExtractor
                                        .getParseMillis() + " walkMs=" + tsElementExtractor.getWalkMillis() + " elapsedMs=" + tsElapsedMs);

        System.out.println("  tree-sitter improvements:");
        System.out.println("    B1 async functions=" + tsElementExtractor.getExtractedAsyncFunctions().size());
        System.out.println("    B2 unpacking-as-any variables=" + tsElementExtractor.getUnpackingAsAnyVariableCount());
        System.out.println("    B3 annotated assignments=" + tsElementExtractor.getAnnotatedAssignmentCount());
        System.out.println("    B3 annotated-only class fields=" + tsElementExtractor.getAnnotatedOnlyClassFieldCount());
        System.out.println("    B4 ERROR nodes (modern syntax tolerance)=" + tsElementExtractor.getErrorNodeCount());
        System.out.println("    B5 control-flow imports=" + tsElementExtractor.getControlFlowImportCount());
        System.out.println("    B5 control-flow classes=" + tsElementExtractor.getControlFlowClassCount());
        System.out.println("    B5 control-flow functions=" + tsElementExtractor.getControlFlowFunctionCount());

        Set<String> bothParsed = new LinkedHashSet<>(antlrResult.succeededPaths());
        System.out.println("  Comparison on files both backends parsed, count=" + bothParsed.size() + ":");
        printOnlyInOneBackend("classes", onlyTreeSitter(classKeys(antlrRegistry, bothParsed), filterSymbols(tsElementExtractor.getExtractedClasses(),
                bothParsed)), onlyAntlr(classKeys(antlrRegistry, bothParsed), filterSymbols(tsElementExtractor.getExtractedClasses(), bothParsed)));
        printOnlyInOneBackend("functions", onlyTreeSitter(functionKeys(antlrRegistry, bothParsed), filterSymbols(tsElementExtractor.getExtractedFunctions(),
                bothParsed)), onlyAntlr(functionKeys(antlrRegistry, bothParsed), filterSymbols(tsElementExtractor.getExtractedFunctions(), bothParsed)));
        printOnlyInOneBackend("variables", onlyTreeSitter(variableKeys(antlrRegistry, bothParsed), filterSymbols(tsElementExtractor.getExtractedVariables(),
                bothParsed)), onlyAntlr(variableKeys(antlrRegistry, bothParsed), filterSymbols(tsElementExtractor.getExtractedVariables(), bothParsed)));

        Assertions.assertNotNull(tsModel);
        Assertions.assertFalse(tsRegistry.getModules().isEmpty() && antlrRegistry.getModules().isEmpty(), "Expected at least one backend to find modules");
    }

    private static AntlrFileByFileResult extractAntlrFileByFile(Path smokePath) throws IOException {
        Python3ElementStorageRegistry registry = new Python3ElementStorageRegistry();
        List<String> failedFiles = new ArrayList<>();
        Set<String> succeededPaths = new LinkedHashSet<>();
        Path root = smokePath.toAbsolutePath().normalize();
        try (var walk = Files.walk(root)) {
            for (Path file : walk.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".py")).toList()) {
                Path absolute = file.toAbsolutePath().normalize();
                String relative = root.relativize(absolute).toString().replace('\\', '/');
                try {
                    Python3ElementStorageRegistry fileRegistry = new Python3ElementStorageRegistry();
                    Python3ElementExtractor extractor = new Python3ElementExtractor(fileRegistry);
                    var charStream = CharStreams.fromReader(Files.newBufferedReader(absolute), relative);
                    Python3Lexer lexer = new Python3Lexer(charStream);
                    CommonTokenStream tokens = new CommonTokenStream(lexer);
                    extractor.extractElements(tokens);
                    new Python3CommentExtractor(fileRegistry).extract(relative, tokens);
                    mergeRegistry(registry, fileRegistry);
                    succeededPaths.add(relative);
                } catch (RuntimeException | IOException e) {
                    String message = e.getClass().getSimpleName() + ": " + e.getMessage();
                    failedFiles.add(relative + " — " + message);
                }
            }
        }
        return new AntlrFileByFileResult(registry, succeededPaths, failedFiles);
    }

    private static void mergeRegistry(Python3ElementStorageRegistry target, Python3ElementStorageRegistry source) {
        target.addVariables(source.getVariables());
        target.addFunctions(source.getFunctions());
        target.addClasses(source.getClasses());
        target.addModules(source.getModules());
        target.addPackages(source.getPackages());
    }

    private static int countModulesWithContent(Python3ElementStorageRegistry registry) {
        int count = 0;
        for (Element module : registry.getModules()) {
            boolean hasContent = !registry.getClassesWithParentIdentifier(module.getIdentifier()).isEmpty() || !registry.getFunctionsWithParentIdentifier(module
                    .getIdentifier()).isEmpty() || !registry.getVariablesWithParentIdentifier(module.getIdentifier()).isEmpty();
            if (hasContent) {
                count++;
            }
        }
        return count;
    }

    private static void printOnlyInOneBackend(String label, List<String> onlyTs, List<String> onlyAntlr) {
        System.out.println("  Only in tree-sitter (" + label + "), count=" + onlyTs.size() + " (first 30):");
        int shown = 0;
        for (String key : onlyTs) {
            if (shown++ >= 30) {
                break;
            }
            System.out.println("    " + key);
        }
        System.out.println("  Only in ANTLR (" + label + "), count=" + onlyAntlr.size() + " (first 30):");
        shown = 0;
        for (String key : onlyAntlr) {
            if (shown++ >= 30) {
                break;
            }
            System.out.println("    " + key);
        }
    }

    private static Set<String> classKeys(Python3ElementStorageRegistry registry, Set<String> allowedPaths) {
        Set<String> keys = new LinkedHashSet<>();
        for (ClassElement element : registry.getClasses()) {
            if (!allowedPaths.contains(element.getPath().replace('\\', '/'))) {
                continue;
            }
            String parent = element.getParentIdentifier() == null ? "" : element.getParentIdentifier().name();
            keys.add(element.getPath() + "::" + parent + "." + element.getName());
        }
        return keys;
    }

    private static Set<String> functionKeys(Python3ElementStorageRegistry registry, Set<String> allowedPaths) {
        Set<String> keys = new LinkedHashSet<>();
        for (Element element : registry.getFunctions()) {
            if (!allowedPaths.contains(element.getPath().replace('\\', '/'))) {
                continue;
            }
            String parent = element.getParentIdentifier() == null ? "" : element.getParentIdentifier().name();
            keys.add(element.getPath() + "::" + parent + "." + element.getName());
        }
        return keys;
    }

    private static Set<String> variableKeys(Python3ElementStorageRegistry registry, Set<String> allowedPaths) {
        Set<String> keys = new LinkedHashSet<>();
        for (VariableElement element : registry.getVariables()) {
            if (!allowedPaths.contains(element.getPath().replace('\\', '/'))) {
                continue;
            }
            String parent = element.getParentIdentifier() == null ? "" : element.getParentIdentifier().name();
            keys.add(element.getPath() + "::" + parent + "." + element.getName());
        }
        return keys;
    }

    private static List<ExtractedSymbol> filterSymbols(List<ExtractedSymbol> symbols, Set<String> allowedPaths) {
        List<ExtractedSymbol> filtered = new ArrayList<>();
        for (ExtractedSymbol symbol : symbols) {
            if (allowedPaths.contains(symbol.relativePath().replace('\\', '/'))) {
                filtered.add(symbol);
            }
        }
        return filtered;
    }

    private static List<String> onlyTreeSitter(Set<String> antlrKeys, List<ExtractedSymbol> tsSymbols) {
        List<String> only = new ArrayList<>();
        for (ExtractedSymbol symbol : tsSymbols) {
            String key = symbol.key();
            String alt = symbol.relativePath() + "::" + (symbol.parentName() == null ? "" : symbol.parentName()) + "." + symbol.name();
            if (!antlrKeys.contains(key) && !antlrKeys.contains(alt)) {
                only.add(symbol.relativePath() + ":" + symbol.startLine() + " " + symbol.name());
            }
        }
        return only;
    }

    private static List<String> onlyAntlr(Set<String> antlrKeys, List<ExtractedSymbol> tsSymbols) {
        Set<String> tsKeys = new LinkedHashSet<>();
        for (ExtractedSymbol symbol : tsSymbols) {
            tsKeys.add(symbol.key());
            tsKeys.add(symbol.relativePath() + "::" + (symbol.parentName() == null ? "" : symbol.parentName()) + "." + symbol.name());
        }
        List<String> only = new ArrayList<>();
        for (String key : antlrKeys) {
            if (!tsKeys.contains(key)) {
                only.add(key);
            }
        }
        return only;
    }

    private static AntlrParseStats countAntlrParseErrors(Path smokePath) throws IOException {
        int errorCount = 0;
        int filesWithErrors = 0;
        try (var walk = Files.walk(smokePath)) {
            for (Path file : walk.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".py")).toList()) {
                CountingListener listener = new CountingListener();
                Python3Lexer lexer = new Python3Lexer(CharStreams.fromPath(file));
                lexer.removeErrorListeners();
                lexer.addErrorListener(listener);
                CommonTokenStream tokens = new CommonTokenStream(lexer);
                Python3Parser parser = new Python3Parser(tokens);
                parser.removeErrorListeners();
                parser.addErrorListener(listener);
                parser.file_input();
                if (listener.errors > 0) {
                    filesWithErrors++;
                    errorCount += listener.errors;
                }
            }
        }
        return new AntlrParseStats(errorCount, filesWithErrors);
    }

    private record AntlrFileByFileResult(Python3ElementStorageRegistry registry, Set<String> succeededPaths, List<String> failedFiles) {
    }

    private record AntlrParseStats(int errorCount, int filesWithErrors) {
    }

    private static final class CountingListener extends BaseErrorListener {
        private int errors;

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
            errors++;
        }
    }
}
