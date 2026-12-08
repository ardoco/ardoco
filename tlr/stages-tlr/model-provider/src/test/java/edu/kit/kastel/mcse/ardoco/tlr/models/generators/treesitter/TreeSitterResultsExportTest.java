/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter;

import static edu.kit.kastel.mcse.ardoco.core.common.JsonHandling.createObjectMapper;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.cpp.CPP14Lexer;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.cpp.CPP14Parser;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.python3.Python3Lexer;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.python3.Python3Parser;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptLexer;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp.CppExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3CommentExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3.Python3Extractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript.TypeScriptExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.python3.Python3ModelMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.CodeExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Exports CodeModels for ANTLR vs tree-sitter backends and writes comparison summaries.
 * Enabled only when {@code RESULTS_EXPORT=true}. Project roots via {@code SAILOR_SRC},
 * {@code CPP_SMOKE_SRC}, {@code C_SMOKE_SRC}, {@code PY_SMOKE_SRC}.
 */
class TreeSitterResultsExportTest {

    private static final String RESULTS_EXPORT_ENV = "RESULTS_EXPORT";
    private static final String SAILOR_SRC_ENV = "SAILOR_SRC";
    private static final String CPP_SMOKE_SRC_ENV = "CPP_SMOKE_SRC";
    private static final String C_SMOKE_SRC_ENV = "C_SMOKE_SRC";
    private static final String PY_SMOKE_SRC_ENV = "PY_SMOKE_SRC";
    private static final int MAX_DIFF_EXAMPLES = 20;
    private static final Path OUT_DIR = Path.of("target", "treesitter-results");

    @Test
    @Timeout(value = 60, unit = TimeUnit.MINUTES)
    @EnabledIfEnvironmentVariable(named = RESULTS_EXPORT_ENV, matches = "true")
    void exportResults() throws Exception {
        Files.createDirectories(OUT_DIR);

        List<ProjectResult> projects = new ArrayList<>();
        Path sailor = resolveEnvDir(SAILOR_SRC_ENV);
        if (sailor != null) {
            projects.add(exportTypeScript("typescript", "sailor", sailor));
        }
        Path tinyxml2 = resolveEnvDir(CPP_SMOKE_SRC_ENV);
        if (tinyxml2 != null) {
            projects.add(exportCpp("cpp", "tinyxml2", tinyxml2));
        }
        Path redis = resolveEnvDir(C_SMOKE_SRC_ENV);
        if (redis != null) {
            projects.add(exportCpp("c", "redis", redis));
        }
        Path requests = resolveEnvDir(PY_SMOKE_SRC_ENV);
        if (requests != null) {
            projects.add(exportPython("python", "requests", requests));
        }

        Assertions.assertFalse(projects.isEmpty(), "At least one of SAILOR_SRC / CPP_SMOKE_SRC / C_SMOKE_SRC / PY_SMOKE_SRC must be set");

        AcmIdentityReport acmIdentity = verifyAcmByteIdentityByRewriting(projects);
        writeSummaries(projects, acmIdentity);
        System.out.println("Wrote summaries to " + OUT_DIR.toAbsolutePath());
        System.out.println("ACM byte-identical on second write: " + acmIdentity.allIdentical());
        if (!acmIdentity.allIdentical()) {
            for (String detail : acmIdentity.differences()) {
                System.out.println("  ACM differ: " + detail);
            }
        }
        System.out.println(Files.readString(OUT_DIR.resolve("summary.md"), StandardCharsets.UTF_8));
    }

    private static Path resolveEnvDir(String envName) {
        String value = Environment.getEnv(envName);
        if (value == null || value.isBlank()) {
            return null;
        }
        Path path = Path.of(value);
        if (!Files.isDirectory(path)) {
            System.out.println("Skipping " + envName + ": not a directory: " + value);
            return null;
        }
        return path.toAbsolutePath().normalize();
    }

    private static ProjectResult exportTypeScript(String language, String project, Path root) throws IOException {
        BackendStats antlr = runTypeScript(language, project, "antlr", root, TypeScriptExtractor.StructureBackend.ANTLR);
        BackendStats treesitter = runTypeScript(language, project, "treesitter", root, TypeScriptExtractor.StructureBackend.TREE_SITTER);
        ElementDiffs diffs = ElementDiffs.compare(antlr.elements(), treesitter.elements());
        return new ProjectResult(language, project, antlr, treesitter, diffs);
    }

    private static BackendStats runTypeScript(String language, String project, String backendLabel, Path root, TypeScriptExtractor.StructureBackend backend)
            throws IOException {
        long started = System.nanoTime();
        List<String> failedFiles = new ArrayList<>();
        try {
            CodeItemRepository repository = new CodeItemRepository();
            TypeScriptExtractor extractor = new TypeScriptExtractor(repository, root.toString(), backend);
            CodeModel model = extractor.extractModel();
            writeAcm(extractor, model, language, project, backendLabel);

            TypeScriptElementStorageRegistry registry;
            int parseErrors;
            int filesWithErrors;
            if (backend == TypeScriptExtractor.StructureBackend.TREE_SITTER) {
                TreeSitterTypeScriptElementExtractor ts = (TreeSitterTypeScriptElementExtractor) extractor.getElementExtractor();
                registry = ts.getElements();
                parseErrors = ts.getErrorNodeCount();
                filesWithErrors = ts.getFilesWithParseErrors();
            } else {
                registry = ((TypeScriptElementExtractor) extractor.getElementExtractor()).getElements();
                AntlrParseStats antlrParse = countTypeScriptAntlrParseErrors(root);
                parseErrors = antlrParse.errorCount();
                filesWithErrors = antlrParse.filesWithErrors();
            }

            ElementBags bags = ElementBags.fromTypeScript(registry);
            CommentStats comments = CommentStats.from(registry.getAllElements());
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            return BackendStats.from(backendLabel, bags, comments, parseErrors, filesWithErrors, failedFiles, elapsedMs, extractor, model, language, project);
        } catch (RuntimeException e) {
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            failedFiles.add(root + " — " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return BackendStats.failed(backendLabel, failedFiles, elapsedMs);
        }
    }

    private static ProjectResult exportCpp(String language, String project, Path root) throws IOException {
        BackendStats antlr = runCpp(language, project, "antlr", root, CppExtractor.StructureBackend.ANTLR);
        BackendStats treesitter = runCpp(language, project, "treesitter", root, CppExtractor.StructureBackend.TREE_SITTER);
        ElementDiffs diffs = ElementDiffs.compare(antlr.elements(), treesitter.elements());
        return new ProjectResult(language, project, antlr, treesitter, diffs);
    }

    private static BackendStats runCpp(String language, String project, String backendLabel, Path root, CppExtractor.StructureBackend backend)
            throws IOException {
        long started = System.nanoTime();
        List<String> failedFiles = new ArrayList<>();
        AntlrParseStats antlrParse = countCppAntlrParseErrors(root);
        try {
            CodeItemRepository repository = new CodeItemRepository();
            CppExtractor extractor = new CppExtractor(repository, root.toString(), backend);
            CodeModel model = extractor.extractModel();
            writeAcm(extractor, model, language, project, backendLabel);

            CppElementStorageRegistry registry;
            int parseErrors;
            int filesWithErrors;
            if (backend == CppExtractor.StructureBackend.TREE_SITTER) {
                TreeSitterCppElementExtractor ts = (TreeSitterCppElementExtractor) extractor.getElementExtractor();
                registry = ts.getElements();
                parseErrors = ts.getErrorNodeCount();
                filesWithErrors = ts.getFilesWithParseErrors();
            } else {
                registry = ((CppElementExtractor) extractor.getElementExtractor()).getElements();
                parseErrors = antlrParse.errorCount();
                filesWithErrors = antlrParse.filesWithErrors();
            }

            ElementBags bags = ElementBags.fromCpp(registry);
            CommentStats comments = CommentStats.from(registry.getAllElements());
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            return BackendStats.from(backendLabel, bags, comments, parseErrors, filesWithErrors, failedFiles, elapsedMs, extractor, model, language, project);
        } catch (RuntimeException | StackOverflowError e) {
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            failedFiles.add(root + " — " + e.getClass().getSimpleName() + ": " + e.getMessage());
            if (backend == CppExtractor.StructureBackend.ANTLR) {
                return new BackendStats(backendLabel, 0, 0, 0, 0, 0, 0, 0, antlrParse.errorCount(), antlrParse.filesWithErrors(), 0, 0, List.copyOf(
                        failedFiles), elapsedMs, ElementBags.empty(), null, null, language, project);
            }
            return BackendStats.failed(backendLabel, failedFiles, elapsedMs);
        }
    }

    private static ProjectResult exportPython(String language, String project, Path root) throws IOException {
        BackendStats antlr = runPythonAntlrFileByFile(language, project, root);
        BackendStats treesitter = runPythonTreeSitter(language, project, root);
        ElementDiffs diffs = ElementDiffs.compare(antlr.elements(), treesitter.elements());
        return new ProjectResult(language, project, antlr, treesitter, diffs);
    }

    private static BackendStats runPythonTreeSitter(String language, String project, Path root) throws IOException {
        long started = System.nanoTime();
        List<String> failedFiles = new ArrayList<>();
        try {
            CodeItemRepository repository = new CodeItemRepository();
            Python3Extractor extractor = new Python3Extractor(repository, root.toString(), Python3Extractor.StructureBackend.TREE_SITTER);
            CodeModel model = extractor.extractModel();
            writeAcm(extractor, model, language, project, "treesitter");

            TreeSitterPythonElementExtractor ts = (TreeSitterPythonElementExtractor) extractor.getElementExtractor();
            Python3ElementStorageRegistry registry = ts.getElements();
            ElementBags bags = ElementBags.fromPython(registry);
            CommentStats comments = CommentStats.from(registry.getAllElements());
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            return BackendStats.from("treesitter", bags, comments, ts.getErrorNodeCount(), ts.getFilesWithParseErrors(), failedFiles, elapsedMs, extractor,
                    model, language, project);
        } catch (RuntimeException e) {
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            failedFiles.add(root + " — " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return BackendStats.failed("treesitter", failedFiles, elapsedMs);
        }
    }

    private static BackendStats runPythonAntlrFileByFile(String language, String project, Path root) throws IOException {
        long started = System.nanoTime();
        Python3ElementStorageRegistry registry = new Python3ElementStorageRegistry();
        List<String> failedFiles = new ArrayList<>();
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
                    mergePythonRegistry(registry, fileRegistry);
                } catch (RuntimeException | IOException e) {
                    failedFiles.add(relative + " — " + e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }

        AntlrParseStats parseStats = countPythonAntlrParseErrors(root);
        CodeItemRepository repository = new CodeItemRepository();
        Python3ModelMapper mapper = new Python3ModelMapper(repository, registry);
        mapper.mapToCodeModel();
        CodeModel model = mapper.getCodeModel();
        Python3Extractor writer = new Python3Extractor(new CodeItemRepository(), root.toString(), Python3Extractor.StructureBackend.ANTLR);
        writeAcm(writer, model, language, project, "antlr");

        ElementBags bags = ElementBags.fromPython(registry);
        CommentStats comments = CommentStats.from(registry.getAllElements());
        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
        return BackendStats.from("antlr", bags, comments, parseStats.errorCount(), parseStats.filesWithErrors(), failedFiles, elapsedMs, writer, model,
                language, project);
    }

    private static void mergePythonRegistry(Python3ElementStorageRegistry target, Python3ElementStorageRegistry source) {
        target.addVariables(source.getVariables());
        target.addFunctions(source.getFunctions());
        target.addClasses(source.getClasses());
        target.addModules(source.getModules());
        target.addPackages(source.getPackages());
    }

    private static AntlrParseStats countPythonAntlrParseErrors(Path root) throws IOException {
        int errorCount = 0;
        int filesWithErrors = 0;
        try (var walk = Files.walk(root)) {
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

    private static AntlrParseStats countTypeScriptAntlrParseErrors(Path root) throws IOException {
        int errorCount = 0;
        int filesWithErrors = 0;
        try (var walk = Files.walk(root)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".ts") || name.endsWith(".d.ts") || name.endsWith(".test.ts") || name.endsWith(".spec.ts")) {
                    continue;
                }
                CountingListener listener = new CountingListener();
                TypeScriptLexer lexer = new TypeScriptLexer(CharStreams.fromPath(file));
                lexer.removeErrorListeners();
                lexer.addErrorListener(listener);
                CommonTokenStream tokens = new CommonTokenStream(lexer);
                TypeScriptParser parser = new TypeScriptParser(tokens);
                parser.removeErrorListeners();
                parser.addErrorListener(listener);
                parser.program();
                if (listener.errors > 0) {
                    filesWithErrors++;
                    errorCount += listener.errors;
                }
            }
        }
        return new AntlrParseStats(errorCount, filesWithErrors);
    }

    private static AntlrParseStats countCppAntlrParseErrors(Path root) throws IOException {
        int errorCount = 0;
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
                if (listener.errors > 0) {
                    filesWithErrors++;
                    errorCount += listener.errors;
                }
            }
        }
        return new AntlrParseStats(errorCount, filesWithErrors);
    }

    private static void writeAcm(CodeExtractor extractor, CodeModel model, String language, String project, String backend) throws IOException {
        String fileName = language + "-" + project + "-" + backend + "-codeModel.acm";
        File out = OUT_DIR.resolve(fileName).toFile();
        extractor.writeOutCodeModel(model, out);
        Assertions.assertTrue(out.isFile(), "Expected ACM file: " + out.getAbsolutePath());
    }

    private static AcmIdentityReport verifyAcmByteIdentityByRewriting(List<ProjectResult> projects) throws IOException {
        ObjectMapper mapper = createObjectMapper();
        List<String> differences = new ArrayList<>();
        int compared = 0;
        for (ProjectResult project : projects) {
            for (BackendStats stats : List.of(project.antlr(), project.treesitter())) {
                if (stats.extractor() == null || stats.model() == null) {
                    continue;
                }
                Path acmPath = OUT_DIR.resolve(stats.language() + "-" + stats.project() + "-" + stats.backend() + "-codeModel.acm");
                if (!Files.isRegularFile(acmPath)) {
                    continue;
                }
                byte[] first = Files.readAllBytes(acmPath);
                stats.extractor().writeOutCodeModel(stats.model(), acmPath.toFile());
                byte[] second = Files.readAllBytes(acmPath);
                compared++;
                if (Arrays.equals(first, second)) {
                    continue;
                }
                differences.add(describeAcmDifference(acmPath.getFileName().toString(), first, second, mapper));
            }
        }
        return new AcmIdentityReport(compared, differences);
    }

    private static String describeAcmDifference(String fileName, byte[] first, byte[] second, ObjectMapper mapper) {
        StringBuilder detail = new StringBuilder(fileName).append(" sizes=").append(first.length).append("/").append(second.length);
        int offset = firstDifferingOffset(first, second);
        detail.append(" firstDiffOffset=").append(offset);
        try {
            JsonNode left = mapper.readTree(first);
            JsonNode right = mapper.readTree(second);
            List<String> pathDiffs = new ArrayList<>();
            collectJsonDiffs(left, right, "", pathDiffs, 10);
            if (!pathDiffs.isEmpty()) {
                detail.append(" jsonPaths=").append(pathDiffs);
            } else {
                detail.append(" jsonTreesEqualButBytesDiffer");
            }
        } catch (JacksonException e) {
            detail.append(" (not valid JSON for structural diff)");
        }
        return detail.toString();
    }

    private static int firstDifferingOffset(byte[] first, byte[] second) {
        int limit = Math.min(first.length, second.length);
        for (int i = 0; i < limit; i++) {
            if (first[i] != second[i]) {
                return i;
            }
        }
        return first.length == second.length ? -1 : limit;
    }

    private static void collectJsonDiffs(JsonNode left, JsonNode right, String path, List<String> out, int max) {
        if (out.size() >= max) {
            return;
        }
        if (left == null || right == null || left.getNodeType() != right.getNodeType()) {
            out.add(path.isEmpty() ? "<root>" : path);
            return;
        }
        if (left.isObject()) {
            Set<String> names = new LinkedHashSet<>();
            for (Map.Entry<String, JsonNode> entry : left.properties()) {
                names.add(entry.getKey());
            }
            for (Map.Entry<String, JsonNode> entry : right.properties()) {
                names.add(entry.getKey());
            }
            for (String name : names) {
                String childPath = path.isEmpty() ? name : path + "." + name;
                collectJsonDiffs(left.get(name), right.get(name), childPath, out, max);
            }
            return;
        }
        if (left.isArray()) {
            if (left.size() != right.size()) {
                out.add(path + "[size " + left.size() + "!=" + right.size() + "]");
                return;
            }
            for (int i = 0; i < left.size() && out.size() < max; i++) {
                collectJsonDiffs(left.get(i), right.get(i), path + "[" + i + "]", out, max);
            }
            return;
        }
        if (!left.equals(right)) {
            out.add(path.isEmpty() ? "<root>" : path);
        }
    }

    private static void writeSummaries(List<ProjectResult> projects, AcmIdentityReport acmIdentity) throws IOException {
        List<Map<String, Object>> jsonProjects = new ArrayList<>();
        StringBuilder md = new StringBuilder();
        md.append("# Tree-sitter Results Export\n\n");
        md.append("## ACM rewrite identity\n\n");
        md.append("- compared files: ").append(acmIdentity.compared()).append('\n');
        md.append("- all byte-identical: ").append(acmIdentity.allIdentical()).append("\n\n");
        if (!acmIdentity.differences().isEmpty()) {
            md.append("Differences:\n");
            for (String difference : acmIdentity.differences()) {
                md.append("- `").append(difference).append("`\n");
            }
            md.append('\n');
        }

        for (ProjectResult project : projects) {
            jsonProjects.add(project.toJson());
            appendMarkdown(md, project);
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("acmIdentity", acmIdentity.toJson());
        root.put("projects", jsonProjects);

        ObjectMapper mapper = createObjectMapper();
        mapper.writerWithDefaultPrettyPrinter().writeValue(OUT_DIR.resolve("summary.json").toFile(), root);
        Files.writeString(OUT_DIR.resolve("summary.md"), md.toString(), StandardCharsets.UTF_8);
    }

    private static void appendMarkdown(StringBuilder md, ProjectResult project) {
        md.append("## ").append(project.language()).append(" / ").append(project.project()).append("\n\n");
        appendBackendTable(md, project.antlr());
        appendBackendTable(md, project.treesitter());
        md.append("### Differences (up to ").append(MAX_DIFF_EXAMPLES).append(" examples)\n\n");
        appendDiffSection(md, "classes", project.diffs().classes());
        appendDiffSection(md, "interfaces", project.diffs().interfaces());
        appendDiffSection(md, "functions", project.diffs().functions());
        appendDiffSection(md, "variables", project.diffs().variables());
        md.append('\n');
    }

    private static void appendBackendTable(StringBuilder md, BackendStats stats) {
        md.append("### Backend: ").append(stats.backend()).append("\n\n");
        md.append("| Metric | Value |\n| --- | --- |\n");
        md.append("| files | ").append(stats.files()).append(" |\n");
        md.append("| files with content | ").append(stats.filesWithContent()).append(" |\n");
        md.append("| packages | ").append(stats.packages()).append(" |\n");
        md.append("| classes | ").append(stats.classes()).append(" |\n");
        md.append("| interfaces | ").append(stats.interfaces()).append(" |\n");
        md.append("| functions | ").append(stats.functions()).append(" |\n");
        md.append("| variables | ").append(stats.variables()).append(" |\n");
        md.append("| elements with comment | ").append(stats.elementsWithComment()).append(" |\n");
        md.append("| comment characters | ").append(stats.commentCharacters()).append(" |\n");
        md.append("| parse errors | ").append(stats.parseErrors()).append(" |\n");
        md.append("| files with errors | ").append(stats.filesWithErrors()).append(" |\n");
        md.append("| failed files | ").append(stats.failedFiles().size()).append(" |\n");
        md.append("| time (ms) | ").append(stats.timeMs()).append(" |\n\n");
        if (!stats.failedFiles().isEmpty()) {
            md.append("Failed files:\n");
            int shown = 0;
            for (String failure : stats.failedFiles()) {
                if (shown++ >= MAX_DIFF_EXAMPLES) {
                    md.append("- … (").append(stats.failedFiles().size() - MAX_DIFF_EXAMPLES).append(" more)\n");
                    break;
                }
                md.append("- `").append(failure).append("`\n");
            }
            md.append('\n');
        }
    }

    private static void appendDiffSection(StringBuilder md, String type, DiffBucket bucket) {
        md.append("#### ").append(type).append("\n\n");
        md.append("- only-in ANTLR (").append(bucket.onlyInAntlr().size()).append(" total):\n");
        appendExamples(md, bucket.onlyInAntlr());
        md.append("- only-in TREE_SITTER (").append(bucket.onlyInTreeSitter().size()).append(" total):\n");
        appendExamples(md, bucket.onlyInTreeSitter());
        md.append("- same name different parent (").append(bucket.sameNameDifferentParent().size()).append(" total):\n");
        appendExamples(md, bucket.sameNameDifferentParent());
        md.append('\n');
    }

    private static void appendExamples(StringBuilder md, List<String> examples) {
        int shown = 0;
        for (String example : examples) {
            if (shown++ >= MAX_DIFF_EXAMPLES) {
                break;
            }
            md.append("  - `").append(example).append("`\n");
        }
        if (examples.isEmpty()) {
            md.append("  - _(none)_\n");
        }
    }

    private record AntlrParseStats(int errorCount, int filesWithErrors) {
    }

    private record CommentStats(int elementsWithComment, int commentCharacters) {
        static CommentStats from(Collection<? extends Element> elements) {
            int withComment = 0;
            int characters = 0;
            for (Element element : elements) {
                String comment = element.getComment();
                if (comment != null && !comment.isBlank()) {
                    withComment++;
                    characters += comment.length();
                }
            }
            return new CommentStats(withComment, characters);
        }

        static CommentStats empty() {
            return new CommentStats(0, 0);
        }
    }

    private record AcmIdentityReport(int compared, List<String> differences) {
        boolean allIdentical() {
            return differences.isEmpty();
        }

        Map<String, Object> toJson() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("compared", compared);
            map.put("allByteIdentical", allIdentical());
            map.put("differences", differences);
            return map;
        }
    }

    private static final class CountingListener extends BaseErrorListener {
        private int errors;

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
            errors++;
        }
    }

    private record ElementRef(String path, String name, String parent) {
        String fullKey() {
            return path + "::" + parent + "." + name;
        }

        String nameKey() {
            return path + "::" + name;
        }
    }

    private record ElementBags(int files, int filesWithContent, int packages, int classes, int interfaces, int functions, int variables,
                               List<ElementRef> classRefs, List<ElementRef> interfaceRefs, List<ElementRef> functionRefs, List<ElementRef> variableRefs) {

        static ElementBags empty() {
            return new ElementBags(0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of());
        }

        static ElementBags fromTypeScript(TypeScriptElementStorageRegistry registry) {
            int withContent = 0;
            for (Element module : registry.getModules()) {
                if (!registry.getClassesWithParentIdentifier(module.getIdentifier()).isEmpty() || !registry.getInterfacesWithParentIdentifier(module
                        .getIdentifier()).isEmpty() || !registry.getFunctionsWithParentIdentifier(module.getIdentifier()).isEmpty() || !registry
                                .getVariablesWithParentIdentifier(module.getIdentifier())
                                .isEmpty()) {
                    withContent++;
                }
            }
            return new ElementBags(registry.getModules().size(), withContent, registry.getPackages().size(), registry.getClasses().size(), registry
                    .getInterfaces()
                    .size(), registry.getFunctions().size(), registry.getVariables().size(), refsFromElements(registry.getClasses()), refsFromElements(registry
                            .getInterfaces()), refsFromElements(registry.getFunctions()), refsFromVariables(registry.getVariables()));
        }

        static ElementBags fromCpp(CppElementStorageRegistry registry) {
            int withContent = 0;
            for (Element file : registry.getFiles()) {
                if (!registry.getContentOfIdentifier(file.getIdentifier()).isEmpty()) {
                    withContent++;
                }
            }
            return new ElementBags(registry.getFiles().size(), withContent, registry.getNamespaces().size(), registry.getClasses().size(), 0, registry
                    .getFunctions()
                    .size(), registry.getVariables().size(), refsFromElements(registry.getClasses()), List.of(), refsFromElements(registry.getFunctions()),
                    refsFromVariables(registry.getVariables()));
        }

        static ElementBags fromPython(Python3ElementStorageRegistry registry) {
            int withContent = 0;
            for (Element module : registry.getModules()) {
                boolean hasContent = !registry.getClassesWithParentIdentifier(module.getIdentifier()).isEmpty() || !registry.getFunctionsWithParentIdentifier(
                        module.getIdentifier()).isEmpty() || !registry.getVariablesWithParentIdentifier(module.getIdentifier()).isEmpty();
                if (hasContent) {
                    withContent++;
                }
            }
            return new ElementBags(registry.getModules().size(), withContent, registry.getPackages().size(), registry.getClasses().size(), 0, registry
                    .getFunctions()
                    .size(), registry.getVariables().size(), refsFromElements(registry.getClasses()), List.of(), refsFromElements(registry.getFunctions()),
                    refsFromVariables(registry.getVariables()));
        }

        private static List<ElementRef> refsFromElements(Collection<? extends Element> elements) {
            List<ElementRef> refs = new ArrayList<>();
            for (Element element : elements) {
                refs.add(toRef(element));
            }
            return refs;
        }

        private static List<ElementRef> refsFromVariables(Collection<VariableElement> elements) {
            List<ElementRef> refs = new ArrayList<>();
            for (VariableElement element : elements) {
                refs.add(toRef(element));
            }
            return refs;
        }

        private static ElementRef toRef(Element element) {
            String path = element.getPath() == null ? "" : element.getPath().replace('\\', '/');
            String parent = element.getParentIdentifier() == null ? "" : element.getParentIdentifier().name();
            return new ElementRef(path, element.getName(), parent);
        }
    }

    private record BackendStats(String backend, int files, int filesWithContent, int packages, int classes, int interfaces, int functions, int variables,
                                int parseErrors, int filesWithErrors, int elementsWithComment, int commentCharacters, List<String> failedFiles, long timeMs,
                                ElementBags elements, CodeExtractor extractor, CodeModel model, String language, String project) {

        static BackendStats from(String backend, ElementBags bags, CommentStats comments, int parseErrors, int filesWithErrors, List<String> failedFiles,
                long timeMs, CodeExtractor extractor, CodeModel model, String language, String project) {
            return new BackendStats(backend, bags.files(), bags.filesWithContent(), bags.packages(), bags.classes(), bags.interfaces(), bags.functions(), bags
                    .variables(), parseErrors, filesWithErrors, comments.elementsWithComment(), comments.commentCharacters(), List.copyOf(failedFiles), timeMs,
                    bags, extractor, model, language, project);
        }

        static BackendStats failed(String backend, List<String> failedFiles, long timeMs) {
            return new BackendStats(backend, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.copyOf(failedFiles), timeMs, ElementBags.empty(), null, null, "", "");
        }

        Map<String, Object> toJson() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("backend", backend);
            map.put("files", files);
            map.put("filesWithContent", filesWithContent);
            map.put("packages", packages);
            map.put("classes", classes);
            map.put("interfaces", interfaces);
            map.put("functions", functions);
            map.put("variables", variables);
            map.put("elementsWithComment", elementsWithComment);
            map.put("commentCharacters", commentCharacters);
            map.put("parseErrors", parseErrors);
            map.put("filesWithErrors", filesWithErrors);
            map.put("failedFiles", failedFiles);
            map.put("timeMs", timeMs);
            return map;
        }
    }

    private record DiffBucket(List<String> onlyInAntlr, List<String> onlyInTreeSitter, List<String> sameNameDifferentParent) {
        Map<String, Object> toJson() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("onlyInAntlr", take(onlyInAntlr));
            map.put("onlyInTreeSitter", take(onlyInTreeSitter));
            map.put("sameNameDifferentParent", take(sameNameDifferentParent));
            map.put("onlyInAntlrTotal", onlyInAntlr.size());
            map.put("onlyInTreeSitterTotal", onlyInTreeSitter.size());
            map.put("sameNameDifferentParentTotal", sameNameDifferentParent.size());
            return map;
        }

        private static List<String> take(List<String> values) {
            if (values.size() <= MAX_DIFF_EXAMPLES) {
                return values;
            }
            return values.subList(0, MAX_DIFF_EXAMPLES);
        }
    }

    private record ElementDiffs(DiffBucket classes, DiffBucket interfaces, DiffBucket functions, DiffBucket variables) {
        static ElementDiffs compare(ElementBags antlr, ElementBags treesitter) {
            return new ElementDiffs(diff(antlr.classRefs(), treesitter.classRefs()), diff(antlr.interfaceRefs(), treesitter.interfaceRefs()), diff(antlr
                    .functionRefs(), treesitter.functionRefs()), diff(antlr.variableRefs(), treesitter.variableRefs()));
        }

        private static DiffBucket diff(List<ElementRef> antlr, List<ElementRef> treesitter) {
            Set<String> antlrKeys = new LinkedHashSet<>();
            Map<String, Set<String>> antlrParentsByName = new LinkedHashMap<>();
            for (ElementRef ref : antlr) {
                antlrKeys.add(ref.fullKey());
                antlrParentsByName.computeIfAbsent(ref.nameKey(), ignored -> new LinkedHashSet<>()).add(ref.parent());
            }

            Set<String> tsKeys = new LinkedHashSet<>();
            Map<String, Set<String>> tsParentsByName = new LinkedHashMap<>();
            for (ElementRef ref : treesitter) {
                tsKeys.add(ref.fullKey());
                tsParentsByName.computeIfAbsent(ref.nameKey(), ignored -> new LinkedHashSet<>()).add(ref.parent());
            }

            List<String> onlyAntlr = new ArrayList<>();
            for (String key : antlrKeys) {
                if (!tsKeys.contains(key)) {
                    onlyAntlr.add(key);
                }
            }
            List<String> onlyTs = new ArrayList<>();
            for (String key : tsKeys) {
                if (!antlrKeys.contains(key)) {
                    onlyTs.add(key);
                }
            }

            List<String> sameNameDifferentParent = new ArrayList<>();
            Set<String> nameKeys = new LinkedHashSet<>();
            nameKeys.addAll(antlrParentsByName.keySet());
            nameKeys.addAll(tsParentsByName.keySet());
            for (String nameKey : nameKeys) {
                Set<String> antlrParents = antlrParentsByName.getOrDefault(nameKey, Set.of());
                Set<String> tsParents = tsParentsByName.getOrDefault(nameKey, Set.of());
                if (antlrParents.isEmpty() || tsParents.isEmpty()) {
                    continue;
                }
                if (!antlrParents.equals(tsParents)) {
                    sameNameDifferentParent.add(nameKey + " antlrParents=" + antlrParents + " treesitterParents=" + tsParents);
                }
            }
            return new DiffBucket(onlyAntlr, onlyTs, sameNameDifferentParent);
        }

        Map<String, Object> toJson() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("classes", classes.toJson());
            map.put("interfaces", interfaces.toJson());
            map.put("functions", functions.toJson());
            map.put("variables", variables.toJson());
            return map;
        }
    }

    private record ProjectResult(String language, String project, BackendStats antlr, BackendStats treesitter, ElementDiffs diffs) {
        Map<String, Object> toJson() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("language", language);
            map.put("project", project);
            map.put("backends", List.of(antlr.toJson(), treesitter.toJson()));
            map.put("differences", diffs.toJson());
            return map;
        }
    }
}
