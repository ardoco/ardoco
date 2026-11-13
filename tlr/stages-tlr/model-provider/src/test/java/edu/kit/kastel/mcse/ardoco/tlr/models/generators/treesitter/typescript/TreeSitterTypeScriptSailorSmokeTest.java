/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.typescript;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor.ErrorOccurrence;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor.ExtractedFunction;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor.FunctionKind;

/**
 * SaiLoR smoke for the tree-sitter TypeScript extractor.
 * <p>
 * Requires environment variable {@code SAILOR_SRC} pointing at SaiLoR's {@code src} directory.
 * Path is never hard-coded.
 */
class TreeSitterTypeScriptSailorSmokeTest {

    private static final String SAILOR_SRC_ENV = "SAILOR_SRC";

    @Test
    @Timeout(value = 25, unit = TimeUnit.MINUTES)
    @EnabledIfEnvironmentVariable(named = SAILOR_SRC_ENV, matches = ".+")
    void extractSailorViaTreeSitter() throws Exception {
        String sailorSrc = Environment.getEnv(SAILOR_SRC_ENV);
        Assertions.assertNotNull(sailorSrc, "SAILOR_SRC must be set");
        Path sailorPath = Path.of(sailorSrc);
        Assertions.assertTrue(Files.isDirectory(sailorPath), "SAILOR_SRC is not a directory: " + sailorSrc);

        long started = System.nanoTime();
        CodeItemRepository repository = new CodeItemRepository();
        TypeScriptExtractor extractor = new TypeScriptExtractor(repository, sailorPath.toString(), TypeScriptExtractor.StructureBackend.TREE_SITTER);
        CodeModel codeModel = extractor.extractModel();
        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;

        Assertions.assertInstanceOf(TreeSitterTypeScriptElementExtractor.class, extractor.getElementExtractor());
        TreeSitterTypeScriptElementExtractor elementExtractor = (TreeSitterTypeScriptElementExtractor) extractor.getElementExtractor();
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
        int filesWithErrorNodes = elementExtractor.getFilesWithParseErrors();
        int totalErrorNodes = elementExtractor.getErrorNodeCount();
        int totalMissingNodes = elementExtractor.getMissingNodeCount();

        System.out.println("SaiLoR tree-sitter smoke test quality:");
        System.out.println("  typescriptCompilationUnits=" + typeScriptUnits);
        System.out.println("  unitsWithContent=" + unitsWithContent);
        System.out.println("  extractedClasses=" + extractedClasses);
        System.out.println("  extractedInterfaces=" + extractedInterfaces);
        System.out.println("  extractedFunctions=" + extractedFunctions);
        System.out.println("  filesWithErrorNodes=" + filesWithErrorNodes);
        System.out.println("  totalErrorNodes=" + totalErrorNodes);
        System.out.println("  totalMissingNodes=" + totalMissingNodes);
        System.out.println("  parseMs=" + elementExtractor.getParseMillis());
        System.out.println("  walkRegistryMs=" + elementExtractor.getWalkMillis());
        System.out.println("  elapsedMs=" + elapsedMs);

        System.out.println("Function kind breakdown:");
        System.out.println("  function_declaration=" + elementExtractor.countFunctionsByKind(FunctionKind.FUNCTION_DECLARATION));
        System.out.println("  method_definition=" + elementExtractor.countFunctionsByKind(FunctionKind.METHOD_DEFINITION));
        System.out.println("  arrow_variable_declarator=" + elementExtractor.countFunctionsByKind(FunctionKind.ARROW_VARIABLE_DECLARATOR));
        System.out.println("  other=" + elementExtractor.countFunctionsByKind(FunctionKind.OTHER));

        System.out.println("ERROR nodes (file:line source):");
        for (ErrorOccurrence error : elementExtractor.getErrorOccurrences()) {
            System.out.println("  " + error.relativePath() + ":" + error.line() + "  " + error.sourceLine());
        }

        System.out.println("Compare:");
        System.out.println("  V3 ANTLR: content 77/83, classes/interfaces/functions 3/138/737, parseErrors 156");
        System.out.println("  TSC:      content 82/83, classes/interfaces/functions 4/148/812");
        System.out.println(
                "  Tree-sitter: content " + unitsWithContent + "/" + typeScriptUnits + ", classes/interfaces/functions " + extractedClasses + "/" + extractedInterfaces + "/" + extractedFunctions + ", ERROR nodes " + totalErrorNodes + " in " + filesWithErrorNodes + " files, parse=" + elementExtractor
                        .getParseMillis() + "ms walk=" + elementExtractor.getWalkMillis() + "ms total=" + elapsedMs + "ms");

        printFunctionsOnlyInTreeSitter(sailorPath, elementExtractor.getExtractedFunctions());

        Assertions.assertTrue(typeScriptUnits > 40, "Expected many TypeScript compilation units, got " + typeScriptUnits);
        Assertions.assertFalse(codeModel.getAllPackages().isEmpty(), "Expected packages from SaiLoR directory structure");
        Assertions.assertTrue(unitsWithContent > typeScriptUnits * 0.50, "Too many empty compilation units");
        Assertions.assertTrue(extractedClasses >= 1, "Expected at least a class, got " + extractedClasses);
        Assertions.assertTrue(extractedInterfaces > 40, "Expected many interfaces, got " + extractedInterfaces);
        Assertions.assertTrue(extractedFunctions > 200, "Expected many functions, got " + extractedFunctions);
    }

    private static void printFunctionsOnlyInTreeSitter(Path sailorPath, List<ExtractedFunction> treeSitterFunctions) {
        Set<String> tscKeys;
        try {
            tscKeys = tryLoadTscFunctionKeys(sailorPath);
        } catch (Exception e) {
            System.out.println("Functions only in tree-sitter (vs TSC): skipped (" + e.getMessage() + ")");
            System.out.println("  Tree-sitter function count=" + treeSitterFunctions.size() + " (TSC baseline count=812)");
            printOtherKindSample(treeSitterFunctions);
            return;
        }
        if (tscKeys.isEmpty()) {
            System.out.println("Functions only in tree-sitter (vs TSC): skipped (could not run extract-symbols from feature/typescript-tsc-hybrid)");
            System.out.println("  Tree-sitter function count=" + treeSitterFunctions.size() + " (TSC baseline count=812)");
            printOtherKindSample(treeSitterFunctions);
            return;
        }

        List<ExtractedFunction> onlyTreeSitter = new ArrayList<>();
        for (ExtractedFunction function : treeSitterFunctions) {
            if (!tscKeys.contains(function.key()) && !tscKeys.contains(simpleKey(function))) {
                onlyTreeSitter.add(function);
            }
        }

        System.out.println("Functions only in tree-sitter (not in TSC), count=" + onlyTreeSitter.size() + " (tree-sitter=" + treeSitterFunctions
                .size() + " tscKeys=" + tscKeys.size() + "):");
        int printed = 0;
        for (ExtractedFunction function : onlyTreeSitter) {
            System.out.println("  [" + function.kind() + "] " + function.relativePath() + ":" + function.startLine() + " " + (function.parentName() == null ?
                    function.name() :
                    function.parentName() + "." + function.name()));
            printed++;
            if (printed >= 200) {
                System.out.println("  ... truncated after 200 entries");
                break;
            }
        }
    }

    private static String simpleKey(ExtractedFunction function) {
        return function.relativePath() + "::" + function.name();
    }

    /**
     * Loads function keys from the TSC extract-symbols script on {@code feature/typescript-tsc-hybrid}.
     * Keys: {@code path::name} and {@code path::parent.name}.
     */
    private static void printOtherKindSample(List<ExtractedFunction> treeSitterFunctions) {
        System.out.println("Sample of OTHER-kind functions (likely vs-TSC extras such as method_signature):");
        int printed = 0;
        for (ExtractedFunction function : treeSitterFunctions) {
            if (function.kind() != FunctionKind.OTHER) {
                continue;
            }
            System.out.println("  [" + function.kind() + "] " + function.relativePath() + ":" + function.startLine() + " " + (function.parentName() == null ?
                    function.name() :
                    function.parentName() + "." + function.name()));
            printed++;
            if (printed >= 80) {
                System.out.println("  ... truncated after 80 OTHER entries");
                break;
            }
        }
    }

    private static Set<String> tryLoadTscFunctionKeys(Path sailorPath) throws Exception {
        String npm = resolveExecutable("npm");
        String node = resolveExecutable("node");
        if (npm == null || node == null) {
            return Set.of();
        }
        Path tempDir = Files.createTempDirectory("ardoco-tsc-compare-");
        try {
            Path script = tempDir.resolve("extract-symbols.mjs");
            Path packageJson = tempDir.resolve("package.json");
            boolean scriptLoaded = writeGitFile("feature/typescript-tsc-hybrid", "tlr/stages-tlr/model-provider/scripts/typescript/extract-symbols.mjs",
                    script);
            boolean packageLoaded = writeGitFile("feature/typescript-tsc-hybrid", "tlr/stages-tlr/model-provider/scripts/typescript/package.json", packageJson);
            if (!scriptLoaded || !packageLoaded) {
                return Set.of();
            }
            if (!runProcess(List.of(npm, "install", "--ignore-scripts"), tempDir, 120)) {
                return Set.of();
            }
            Path outJson = tempDir.resolve("symbols.json");
            if (!runProcess(List.of(node, script.toAbsolutePath().toString(), "--root", sailorPath.toAbsolutePath().toString(), "--out", outJson
                    .toAbsolutePath()
                    .toString()), tempDir, 300)) {
                return Set.of();
            }
            if (!Files.isRegularFile(outJson)) {
                return Set.of();
            }
            return parseTscFunctionKeys(outJson);
        } finally {
            deleteRecursively(tempDir);
        }
    }

    private static String resolveExecutable(String name) {
        String pathEnv = Environment.getEnv("PATH");
        if (pathEnv == null || pathEnv.isBlank()) {
            return null;
        }
        String[] extensions = System.getProperty("os.name", "").toLowerCase().contains("win") ?
                new String[] { ".cmd", ".exe", ".bat", "" } :
                new String[] { "" };
        for (String dir : pathEnv.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator))) {
            if (dir.isBlank()) {
                continue;
            }
            for (String extension : extensions) {
                Path candidate = Path.of(dir, name + extension);
                if (Files.isRegularFile(candidate)) {
                    return candidate.toAbsolutePath().toString();
                }
            }
        }
        return null;
    }

    private static Set<String> parseTscFunctionKeys(Path jsonFile) throws IOException {
        ObjectMapper mapper = JsonHandling.createObjectMapper();
        JsonNode root = mapper.readTree(jsonFile.toFile());
        Set<String> keys = new LinkedHashSet<>();
        JsonNode files = root.get("files");
        if (files == null || !files.isArray()) {
            return keys;
        }
        for (JsonNode file : files) {
            String path = file.path("path").asText("");
            JsonNode functions = file.get("functions");
            if (functions == null || !functions.isArray()) {
                continue;
            }
            for (JsonNode function : functions) {
                String name = function.path("name").asText("");
                if (name.isBlank()) {
                    continue;
                }
                JsonNode parent = function.get("parentName");
                String parentName = parent == null || parent.isNull() ? null : parent.asText();
                keys.add(path + "::" + name);
                if (parentName != null && !parentName.isBlank()) {
                    keys.add(path + "::" + parentName + "." + name);
                } else {
                    keys.add(path + "::" + name);
                }
            }
        }
        return keys;
    }

    private static boolean writeGitFile(String branch, String repoPath, Path destination) throws IOException, InterruptedException {
        Process process = new ProcessBuilder("git", "show", branch + ":" + repoPath).redirectErrorStream(true).start();
        String content;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
            content = builder.toString();
        }
        boolean finished = process.waitFor(60, TimeUnit.SECONDS);
        if (!finished || process.exitValue() != 0 || content.isBlank() || content.startsWith("fatal:")) {
            return false;
        }
        Files.writeString(destination, content, StandardCharsets.UTF_8);
        return true;
    }

    private static boolean runProcess(List<String> command, Path workDir, int timeoutSeconds) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workDir.toFile());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            while (reader.readLine() != null) {
                // drain
            }
        }
        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            return false;
        }
        return process.exitValue() == 0;
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            List<Path> paths = walk.sorted((a, b) -> b.compareTo(a)).toList();
            for (Path path : paths) {
                Files.deleteIfExists(path);
            }
        }
    }
}
