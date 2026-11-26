/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.cpp.CPP14Lexer;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.cpp.CPP14Parser;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor.ExtractedSymbol;

/**
 * Compares ANTLR (baseline) and tree-sitter C/C++ extraction on the same folder.
 * Requires {@code CPP_SMOKE_SRC} pointing at a C/C++ source root.
 * <p>
 * C++ models map to {@code CodeAssembly}, not {@code CodeCompilationUnit}, so this smoke reports
 * registry file counts and files-with-content instead of units/withContent.
 */
class TreeSitterCppSmokeTest {

    private static final String CPP_SMOKE_SRC_ENV = "CPP_SMOKE_SRC";
    /** Qualified ctor like {@code Car::Car(} or {@code Garage::Mechanic::Mechanic(}. */
    private static final Pattern QUALIFIED_CTOR = Pattern.compile("^(?:[A-Za-z_]\\w*::)+([A-Za-z_]\\w*)\\(");
    /** ANTLR often stores the same as {@code ::Car(} after misparsing the qualifier as a type. */
    private static final Pattern ANTLR_BARE_CTOR = Pattern.compile("^::([A-Za-z_]\\w*)\\(");

    @Test
    @Timeout(value = 25, unit = TimeUnit.MINUTES)
    @EnabledIfEnvironmentVariable(named = CPP_SMOKE_SRC_ENV, matches = ".+")
    void compareAntlrAndTreeSitter() throws Exception {
        String smokeSrc = Environment.getEnv(CPP_SMOKE_SRC_ENV);
        Assertions.assertNotNull(smokeSrc, "CPP_SMOKE_SRC must be set");
        Path smokePath = Path.of(smokeSrc);
        Assertions.assertTrue(Files.isDirectory(smokePath), "CPP_SMOKE_SRC is not a directory: " + smokeSrc);

        // ANTLR only walks .cpp/.h and can NPE on C-heavy headers; catch so .c tree-sitter runs still report.
        long antlrStarted = System.nanoTime();
        CodeModel antlrModel = null;
        CppElementStorageRegistry antlrRegistry = new CppElementStorageRegistry();
        String antlrFailure = null;
        long antlrMs;
        try {
            CodeItemRepository antlrRepo = new CodeItemRepository();
            CppExtractor antlrExtractor = new CppExtractor(antlrRepo, smokePath.toString(), CppExtractor.StructureBackend.ANTLR);
            antlrModel = antlrExtractor.extractModel();
            CppElementExtractor antlrElementExtractor = (CppElementExtractor) antlrExtractor.getElementExtractor();
            antlrRegistry = antlrElementExtractor.getElements();
        } catch (RuntimeException e) {
            antlrFailure = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        antlrMs = (System.nanoTime() - antlrStarted) / 1_000_000L;
        AntlrParseStats antlrParseStats = countAntlrParseErrors(smokePath);

        long tsStarted = System.nanoTime();
        CodeItemRepository tsRepo = new CodeItemRepository();
        CppExtractor tsExtractor = new CppExtractor(tsRepo, smokePath.toString(), CppExtractor.StructureBackend.TREE_SITTER);
        CodeModel tsModel = tsExtractor.extractModel();
        long tsElapsedMs = (System.nanoTime() - tsStarted) / 1_000_000L;
        Assertions.assertInstanceOf(TreeSitterCppElementExtractor.class, tsExtractor.getElementExtractor());
        TreeSitterCppElementExtractor tsElementExtractor = (TreeSitterCppElementExtractor) tsExtractor.getElementExtractor();
        CppElementStorageRegistry tsRegistry = tsElementExtractor.getElements();

        int antlrFiles = antlrRegistry.getFiles().size();
        int antlrWithContent = countFilesWithContent(antlrRegistry);
        int tsFiles = tsRegistry.getFiles().size();
        int tsWithContent = countFilesWithContent(tsRegistry);

        System.out.println("C/C++ smoke comparison (CPP_SMOKE_SRC=" + smokePath.toAbsolutePath() + "):");
        if (antlrFailure != null) {
            System.out.println("  ANTLR:      FAILED (" + antlrFailure + ") elapsedMs=" + antlrMs + " parseErrors=" + antlrParseStats
                    .errorCount() + " filesWithErrors=" + antlrParseStats.filesWithErrors());
        } else {
            System.out.println("  ANTLR:      files=" + antlrFiles + " filesWithContent=" + antlrWithContent + " namespaces=" + antlrRegistry.getNamespaces()
                    .size() + " classes=" + antlrRegistry.getClasses().size() + " functions=" + antlrRegistry.getFunctions()
                            .size() + " variables=" + antlrRegistry.getVariables().size() + " parseErrors=" + antlrParseStats
                                    .errorCount() + " filesWithErrors=" + antlrParseStats.filesWithErrors() + " elapsedMs=" + antlrMs);
        }
        System.out.println("  Tree-sitter: files=" + tsFiles + " filesWithContent=" + tsWithContent + " namespaces=" + tsRegistry.getNamespaces()
                .size() + " classes=" + tsRegistry.getClasses().size() + " functions=" + tsRegistry.getFunctions().size() + " variables=" + tsRegistry
                        .getVariables()
                        .size() + " ERROR nodes=" + tsElementExtractor.getErrorNodeCount() + " filesWithErrors=" + tsElementExtractor
                                .getFilesWithParseErrors() + " parseMs=" + tsElementExtractor.getParseMillis() + " walkMs=" + tsElementExtractor
                                        .getWalkMillis() + " visitMs=" + tsElementExtractor.getVisitMillis() + " commentMs=" + tsElementExtractor
                                                .getCommentMatchMillis() + " errorCountMs=" + tsElementExtractor
                                                        .getErrorCountMillis() + " elapsedMs=" + tsElapsedMs);
        if (antlrFailure == null) {
            Assertions.assertNotNull(antlrModel);
        }
        Assertions.assertNotNull(tsModel);

        DiffBucket functionDiff = classifyFunctionDiff(functionKeys(antlrRegistry), tsElementExtractor.getExtractedFunctions());
        printKnownAntlrCtorMisparse(functionDiff.knownAntlrCtorMisparse());
        printDetailedFunctionDiff(smokePath, functionDiff);
        printOnlyInOneBackend("classes", onlyTreeSitter(classKeys(antlrRegistry), tsElementExtractor.getExtractedClasses()), onlyAntlr(classKeys(antlrRegistry),
                tsElementExtractor.getExtractedClasses()));
        List<String> onlyAntlrVariables = onlyAntlr(variableKeys(antlrRegistry), tsElementExtractor.getExtractedVariables());
        System.out.println("  Only in ANTLR (variables), count=" + onlyAntlrVariables.size() + " (all):");
        for (String key : onlyAntlrVariables) {
            System.out.println("    " + key);
        }
        printOnlyInOneBackend("variables-ts-sample", onlyTreeSitter(variableKeys(antlrRegistry), tsElementExtractor.getExtractedVariables()), List.of());
        printOnlyInOneBackend("namespaces", onlyTreeSitter(namespaceKeys(antlrRegistry), tsElementExtractor.getExtractedNamespaces()), onlyAntlr(namespaceKeys(
                antlrRegistry), tsElementExtractor.getExtractedNamespaces()));

        Assertions.assertFalse(tsRegistry.getFiles().isEmpty() && antlrRegistry.getFiles().isEmpty(), "Expected at least one backend to find files");
    }

    private static void printDetailedFunctionDiff(Path smokePath, DiffBucket functionDiff) throws IOException {
        System.out.println("  Only in ANTLR (functions), count=" + functionDiff.onlyAntlr().size() + " (all):");
        for (String key : functionDiff.onlyAntlr()) {
            System.out.println("    " + key);
        }

        List<ExtractedSymbol> onlyTs = functionDiff.onlyTreeSitter();
        System.out.println("  Only in tree-sitter (functions), count=" + onlyTs.size() + " (first 30 with source, grouped by reason):");
        List<ExtractedSymbol> inlineMethod = new ArrayList<>();
        List<ExtractedSymbol> destructor = new ArrayList<>();
        List<ExtractedSymbol> operatorFn = new ArrayList<>();
        List<ExtractedSymbol> other = new ArrayList<>();
        for (ExtractedSymbol symbol : onlyTs) {
            String name = symbol.name();
            if (name.contains("~")) {
                destructor.add(symbol);
            } else if (name.contains("operator")) {
                operatorFn.add(symbol);
            } else if (symbol.parentName() != null && !name.contains("::")) {
                inlineMethod.add(symbol);
            } else {
                other.add(symbol);
            }
        }
        int remaining = 30;
        remaining = printGroupedTsFunctions(smokePath, "inline/header method (no :: in name)", inlineMethod, remaining);
        remaining = printGroupedTsFunctions(smokePath, "destructor", destructor, remaining);
        remaining = printGroupedTsFunctions(smokePath, "operator", operatorFn, remaining);
        printGroupedTsFunctions(smokePath, "other", other, remaining);
    }

    private static int printGroupedTsFunctions(Path smokePath, String reason, List<ExtractedSymbol> symbols, int remaining) throws IOException {
        if (remaining <= 0 || symbols.isEmpty()) {
            if (!symbols.isEmpty()) {
                System.out.println("    [" + reason + "] (+" + symbols.size() + " not shown)");
            }
            return remaining;
        }
        System.out.println("    [" + reason + "] showing up to " + remaining + " of " + symbols.size() + ":");
        int printed = 0;
        for (ExtractedSymbol symbol : symbols) {
            if (printed >= remaining) {
                break;
            }
            String sourceLine = readSourceLine(smokePath, symbol.relativePath(), symbol.startLine());
            System.out.println("      " + symbol.relativePath() + ":" + symbol.startLine() + " " + (symbol.parentName() == null ?
                    symbol.name() :
                    symbol.parentName() + "." + symbol.name()) + " | " + sourceLine);
            printed++;
        }
        return remaining - printed;
    }

    private static String readSourceLine(Path root, String relativePath, int oneBasedLine) throws IOException {
        Path file = root.resolve(relativePath);
        if (!Files.isRegularFile(file) || oneBasedLine < 1) {
            return "";
        }
        List<String> lines = Files.readAllLines(file);
        if (oneBasedLine > lines.size()) {
            return "";
        }
        return lines.get(oneBasedLine - 1).trim();
    }

    private static int countFilesWithContent(CppElementStorageRegistry registry) {
        int count = 0;
        for (Element file : registry.getFiles()) {
            if (!registry.getContentOfIdentifier(file.getIdentifier()).isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private static Set<String> functionKeys(CppElementStorageRegistry registry) {
        Set<String> keys = new LinkedHashSet<>();
        for (Element function : registry.getFunctions()) {
            keys.add(simpleKey(function.getPath(), function.getName()));
        }
        return keys;
    }

    private static Set<String> classKeys(CppElementStorageRegistry registry) {
        Set<String> keys = new LinkedHashSet<>();
        for (ClassElement clazz : registry.getClasses()) {
            keys.add(simpleKey(clazz.getPath(), clazz.getName()));
        }
        return keys;
    }

    private static Set<String> variableKeys(CppElementStorageRegistry registry) {
        Set<String> keys = new LinkedHashSet<>();
        for (VariableElement variable : registry.getVariables()) {
            keys.add(simpleKey(variable.getPath(), variable.getName()));
        }
        return keys;
    }

    private static Set<String> namespaceKeys(CppElementStorageRegistry registry) {
        Set<String> keys = new LinkedHashSet<>();
        for (Element namespace : registry.getNamespaces()) {
            keys.add(simpleKey(namespace.getPath(), namespace.getName()));
        }
        return keys;
    }

    private static String simpleKey(String path, String name) {
        return normalizePath(path) + "::" + name;
    }

    private static DiffBucket classifyFunctionDiff(Set<String> antlrKeys, List<ExtractedSymbol> treeSitterSymbols) {
        Set<String> tsKeys = new LinkedHashSet<>();
        for (ExtractedSymbol symbol : treeSitterSymbols) {
            tsKeys.add(simpleKey(symbol.relativePath(), symbol.name()));
        }

        List<ExtractedSymbol> onlyTs = new ArrayList<>();
        List<ExtractedSymbol> knownCtor = new ArrayList<>();
        Set<String> claimedAntlrKeys = new LinkedHashSet<>();

        for (ExtractedSymbol symbol : treeSitterSymbols) {
            String key = simpleKey(symbol.relativePath(), symbol.name());
            if (antlrKeys.contains(key)) {
                continue;
            }
            if (looksLikeQualifiedConstructor(symbol.name())) {
                knownCtor.add(symbol);
                String bareKey = antlrBareCtorKey(symbol);
                if (bareKey != null) {
                    claimedAntlrKeys.add(bareKey);
                }
            } else {
                onlyTs.add(symbol);
            }
        }

        List<String> onlyAntlr = new ArrayList<>();
        for (String key : antlrKeys) {
            if (tsKeys.contains(key) || claimedAntlrKeys.contains(key)) {
                continue;
            }
            String name = nameFromKey(key);
            if (ANTLR_BARE_CTOR.matcher(name).lookingAt() && hasMatchingQualifiedCtor(extractPathFromKey(key), name, treeSitterSymbols)) {
                continue;
            }
            onlyAntlr.add(key);
        }
        return new DiffBucket(onlyTs, onlyAntlr, knownCtor);
    }

    private static boolean looksLikeQualifiedConstructor(String name) {
        Matcher matcher = QUALIFIED_CTOR.matcher(name);
        if (!matcher.find()) {
            return false;
        }
        String beforeParen = name.substring(0, name.indexOf('('));
        String[] parts = beforeParen.split("::");
        return parts.length >= 2 && parts[parts.length - 1].equals(parts[parts.length - 2]);
    }

    private static String antlrBareCtorKey(ExtractedSymbol symbol) {
        Matcher matcher = QUALIFIED_CTOR.matcher(symbol.name());
        if (!matcher.find()) {
            return null;
        }
        String ctorName = matcher.group(1);
        int paren = symbol.name().indexOf('(');
        if (paren < 0) {
            return null;
        }
        return simpleKey(symbol.relativePath(), "::" + ctorName + symbol.name().substring(paren));
    }

    private static boolean hasMatchingQualifiedCtor(String path, String antlrBareName, List<ExtractedSymbol> treeSitterSymbols) {
        Matcher bare = ANTLR_BARE_CTOR.matcher(antlrBareName);
        if (!bare.find()) {
            return false;
        }
        String ctorName = bare.group(1);
        int paren = antlrBareName.indexOf('(');
        if (paren < 0) {
            return false;
        }
        String params = antlrBareName.substring(paren);
        String normalizedPath = normalizePath(path);
        for (ExtractedSymbol symbol : treeSitterSymbols) {
            if (!normalizePath(symbol.relativePath()).equals(normalizedPath)) {
                continue;
            }
            if (!looksLikeQualifiedConstructor(symbol.name())) {
                continue;
            }
            Matcher q = QUALIFIED_CTOR.matcher(symbol.name());
            if (q.find() && ctorName.equals(q.group(1)) && symbol.name().endsWith(params)) {
                return true;
            }
        }
        return false;
    }

    private static String extractPathFromKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        for (String ext : List.of(".cpp::", ".cc::", ".cxx::", ".h::", ".hpp::", ".c::", ".hh::", ".hxx::")) {
            int idx = lower.indexOf(ext);
            if (idx >= 0) {
                return key.substring(0, idx + ext.length() - 2);
            }
        }
        int sep = key.indexOf("::");
        return sep < 0 ? key : key.substring(0, sep);
    }

    private static String nameFromKey(String key) {
        String path = extractPathFromKey(key);
        if (key.length() > path.length() + 2 && key.startsWith(path + "::")) {
            return key.substring(path.length() + 2);
        }
        int sep = key.indexOf("::");
        return sep < 0 ? key : key.substring(sep + 2);
    }

    private static List<ExtractedSymbol> onlyTreeSitter(Set<String> antlrKeys, List<ExtractedSymbol> treeSitterSymbols) {
        List<ExtractedSymbol> onlyTs = new ArrayList<>();
        for (ExtractedSymbol symbol : treeSitterSymbols) {
            if (!antlrKeys.contains(simpleKey(symbol.relativePath(), symbol.name()))) {
                onlyTs.add(symbol);
            }
        }
        return onlyTs;
    }

    private static List<String> onlyAntlr(Set<String> antlrKeys, List<ExtractedSymbol> treeSitterSymbols) {
        Set<String> tsKeys = new LinkedHashSet<>();
        for (ExtractedSymbol symbol : treeSitterSymbols) {
            tsKeys.add(simpleKey(symbol.relativePath(), symbol.name()));
        }
        List<String> onlyAntlr = new ArrayList<>();
        for (String key : antlrKeys) {
            if (!tsKeys.contains(key)) {
                onlyAntlr.add(key);
            }
        }
        return onlyAntlr;
    }

    private static void printKnownAntlrCtorMisparse(List<ExtractedSymbol> known) {
        System.out.println("  known ANTLR misparse (qualified constructor parsed as type + ::Name), count=" + known.size() + ":");
        int printed = 0;
        for (ExtractedSymbol symbol : known) {
            System.out.println("    " + symbol.relativePath() + ":" + symbol.startLine() + " " + (symbol.parentName() == null ?
                    symbol.name() :
                    symbol.parentName() + "." + symbol.name()));
            printed++;
            if (printed >= 80) {
                System.out.println("    ... truncated");
                break;
            }
        }
    }

    private static void printOnlyInOneBackend(String kind, List<ExtractedSymbol> onlyTs, List<String> onlyAntlr) {
        System.out.println("  Only in tree-sitter (" + kind + "), count=" + onlyTs.size() + ":");
        int printed = 0;
        for (ExtractedSymbol symbol : onlyTs) {
            System.out.println("    " + symbol.relativePath() + ":" + symbol.startLine() + " " + (symbol.parentName() == null ?
                    symbol.name() :
                    symbol.parentName() + "." + symbol.name()));
            printed++;
            if (printed >= 80) {
                System.out.println("    ... truncated");
                break;
            }
        }
        System.out.println("  Only in ANTLR (" + kind + "), count=" + onlyAntlr.size() + ":");
        printed = 0;
        for (String key : onlyAntlr) {
            System.out.println("    " + key);
            printed++;
            if (printed >= 80) {
                System.out.println("    ... truncated");
                break;
            }
        }
    }

    private static String normalizePath(String path) {
        return path.replace('\\', '/');
    }

    private static AntlrParseStats countAntlrParseErrors(Path root) throws IOException {
        int errors = 0;
        int filesWithErrors = 0;
        try (var walk = Files.walk(root)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!(name.endsWith(".cpp") || name.endsWith(".h"))) {
                    continue;
                }
                CountingListener listener = new CountingListener();
                CPP14Lexer lexer = new CPP14Lexer(CharStreams.fromPath(file));
                lexer.removeErrorListeners();
                lexer.addErrorListener(listener);
                CommonTokenStream tokens = new CommonTokenStream(lexer);
                CPP14Parser parser = new CPP14Parser(tokens);
                parser.removeErrorListeners();
                parser.addErrorListener(listener);
                parser.translationUnit();
                if (listener.count > 0) {
                    filesWithErrors++;
                    errors += listener.count;
                }
            }
        }
        return new AntlrParseStats(errors, filesWithErrors);
    }

    private record AntlrParseStats(int errorCount, int filesWithErrors) {
    }

    private record DiffBucket(List<ExtractedSymbol> onlyTreeSitter, List<String> onlyAntlr, List<ExtractedSymbol> knownAntlrCtorMisparse) {
    }

    private static final class CountingListener extends BaseErrorListener {
        private int count;

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
            count++;
        }
    }
}
