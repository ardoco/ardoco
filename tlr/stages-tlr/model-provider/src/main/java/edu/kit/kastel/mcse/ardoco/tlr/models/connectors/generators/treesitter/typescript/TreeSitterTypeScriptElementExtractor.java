/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

import org.antlr.v4.runtime.CommonTokenStream;
import org.jspecify.annotations.Nullable;
import org.treesitter.TSLanguage;
import org.treesitter.TSNode;
import org.treesitter.TSParser;
import org.treesitter.TSTree;
import org.treesitter.TreeSitterTypescript;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Comment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.PackageElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.TreeSitterUnusedCommentExtractor;

/**
 * Tree-sitter based TypeScript structure extractor. Fills the same
 * {@link TypeScriptElementStorageRegistry} used by the ANTLR path so mappers stay unchanged.
 * <p>
 * Anonymous callbacks passed as arguments are not counted as functions (only named
 * {@code function_declaration}/{@code method_definition}/{@code variable_declarator} bindings
 * and interface {@code method_signature}s). Nested/local functions inside a function body are
 * also skipped.
 * <p>
 * Known grammar limitation (tree-sitter-typescript 0.23.2): a property named {@code abstract}
 * (e.g. {@code abstract?: string} in an interface) produces an {@code ERROR} node. The surrounding
 * interface is usually still recovered; see {@code typescript/known-issues/AbstractProperty.ts}.
 */
public final class TreeSitterTypeScriptElementExtractor extends ElementExtractor {

    public enum FunctionKind {
        FUNCTION_DECLARATION, METHOD_DEFINITION, ARROW_VARIABLE_DECLARATOR, OTHER
    }

    public record ErrorOccurrence(String relativePath, int line, String sourceLine) {
    }

    public record ExtractedFunction(String name, String relativePath, int startLine, FunctionKind kind, @Nullable String parentName) {
        public String key() {
            return relativePath + "::" + (parentName == null ? "" : parentName + ".") + name;
        }
    }

    private final TypeScriptElementStorageRegistry elementRegistry;
    private final LinkedHashMap<String, List<String>> pendingImportsByPath = new LinkedHashMap<>();
    private final List<ErrorOccurrence> errorOccurrences = new ArrayList<>();
    private final List<ExtractedFunction> extractedFunctions = new ArrayList<>();
    private final List<Comment> extractedComments = new ArrayList<>();

    private int errorNodeCount;
    private int missingNodeCount;
    private int filesWithErrorNodes;
    private long parseNanos;
    private long walkNanos;
    private byte[] currentSourceBytes = new byte[0];
    private String[] currentSourceLines = new String[0];

    public TreeSitterTypeScriptElementExtractor() {
        this(new TypeScriptElementStorageRegistry());
    }

    public TreeSitterTypeScriptElementExtractor(TypeScriptElementStorageRegistry elementRegistry) {
        super(new TreeSitterUnusedCommentExtractor(elementRegistry));
        this.elementRegistry = elementRegistry;
    }

    /**
     * True {@code ERROR} nodes only. {@link #getMissingNodeCount()} is reported separately
     * (tree-sitter often inserts {@code MISSING} punctuation under ASI).
     */
    public int getParseErrorCount() {
        return errorNodeCount;
    }

    public int getErrorNodeCount() {
        return errorNodeCount;
    }

    public int getMissingNodeCount() {
        return missingNodeCount;
    }

    public int getFilesWithParseErrors() {
        return filesWithErrorNodes;
    }

    public List<String> getParseErrorMessages() {
        return List.of();
    }

    public List<ErrorOccurrence> getErrorOccurrences() {
        return Collections.unmodifiableList(errorOccurrences);
    }

    public List<ExtractedFunction> getExtractedFunctions() {
        return Collections.unmodifiableList(extractedFunctions);
    }

    public List<Comment> getExtractedComments() {
        return Collections.unmodifiableList(extractedComments);
    }

    public long getParseMillis() {
        return parseNanos / 1_000_000L;
    }

    public long getWalkMillis() {
        return walkNanos / 1_000_000L;
    }

    public int countFunctionsByKind(FunctionKind kind) {
        int count = 0;
        for (ExtractedFunction function : extractedFunctions) {
            if (function.kind() == kind) {
                count++;
            }
        }
        return count;
    }

    @Override
    public TypeScriptElementStorageRegistry getElements() {
        return new TypeScriptElementStorageRegistry(elementRegistry);
    }

    @Override
    protected List<Path> getFiles(String directoryPath) {
        Path dir = Path.of(directoryPath);
        List<Path> typeScriptFiles = new ArrayList<>();
        try (var files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                String absolute = file.toString();
                if (!absolute.endsWith(".ts") || absolute.endsWith(".d.ts")) {
                    continue;
                }
                if (name.endsWith(".test.ts") || name.endsWith(".spec.ts")) {
                    continue;
                }
                typeScriptFiles.add(file);
            }
        } catch (IOException e) {
            logger.error("I/O operation failed", e);
        }
        return typeScriptFiles;
    }

    @Override
    public void extract(String directoryPath) {
        Path root = Path.of(directoryPath).toAbsolutePath().normalize();
        List<Path> files = getFiles(directoryPath);
        errorNodeCount = 0;
        missingNodeCount = 0;
        filesWithErrorNodes = 0;
        parseNanos = 0L;
        walkNanos = 0L;
        pendingImportsByPath.clear();
        errorOccurrences.clear();
        extractedFunctions.clear();
        extractedComments.clear();

        if (files.isEmpty()) {
            return;
        }

        TSParser parser;
        try {
            TSLanguage language = new TreeSitterTypescript();
            parser = new TSParser();
            parser.setLanguage(language);
        } catch (UnsatisfiedLinkError | ExceptionInInitializerError | RuntimeException e) {
            logger.warn("Tree-sitter TypeScript native library unavailable; skipping extraction for {}", directoryPath, e);
            return;
        }

        int index = 0;
        for (Path file : files) {
            index++;
            Path absolute = file.toAbsolutePath().normalize();
            Path relative = root.relativize(absolute);
            logger.debug("TypeScript tree-sitter extract {}/{}: {}", index, files.size(), relative);
            extractFile(parser, absolute, relative);
        }
    }

    private void extractFile(TSParser parser, Path absoluteFile, Path relativeFile) {
        String relativePath = relativeFile.toString().replace('\\', '/');
        try {
            currentSourceBytes = Files.readAllBytes(absoluteFile);
        } catch (IOException e) {
            logger.error("Failed to read {}", absoluteFile, e);
            return;
        }
        String source = new String(currentSourceBytes, StandardCharsets.UTF_8);
        currentSourceLines = source.split("\\R", -1);

        long parseStarted = System.nanoTime();
        TSTree tree = parser.parseString(null, source);
        TSNode root = tree.getRootNode();
        parseNanos += System.nanoTime() - parseStarted;

        long walkStarted = System.nanoTime();
        if (root.hasError()) {
            int errorsBefore = errorNodeCount;
            countErrorAndMissingNodes(root, relativePath);
            if (errorNodeCount > errorsBefore) {
                filesWithErrorNodes++;
            }
        }

        ElementIdentifier moduleIdentifier = new ElementIdentifier(moduleNameFromPath(relativePath), relativePath, Type.MODULE);
        List<Comment> fileComments = new ArrayList<>();
        // Comments are grammar extras — collect via full child walk (not named-only cursor).
        collectComments(root, relativePath, fileComments);
        visitNode(root, moduleIdentifier, relativePath, null, false);
        addModule(relativePath);
        // Match only after this file's elements exist (doc comments sit above their targets).
        if (!fileComments.isEmpty()) {
            elementRegistry.addComments(fileComments);
        }
        extractedComments.addAll(fileComments);
        walkNanos += System.nanoTime() - walkStarted;
    }

    private void collectComments(TSNode node, String path, List<Comment> fileComments) {
        if (node.isNull()) {
            return;
        }
        if ("comment".equals(node.getType())) {
            visitComment(node, path, fileComments);
        }
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            collectComments(node.getChild(i), path, fileComments);
        }
    }

    private void visitNode(TSNode node, ElementIdentifier moduleIdentifier, String path, @Nullable ElementIdentifier typeParent, boolean insideFunctionBody) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        switch (type) {
            case "import_statement" -> visitImportStatement(node, path);
            case "class_declaration", "abstract_class_declaration", "enum_declaration" -> visitClassLike(node, moduleIdentifier, path);
            case "interface_declaration" -> visitInterface(node, moduleIdentifier, path);
            case "function_declaration", "generator_function_declaration" -> {
                if (!insideFunctionBody) {
                    visitFunctionDeclaration(node, moduleIdentifier, path, type);
                }
            }
            case "method_definition" -> visitMethodDefinition(node, typeParent, path);
            case "method_signature" -> visitMethodSignature(node, typeParent, path);
            case "variable_declarator" -> {
                if (!insideFunctionBody) {
                    // Class-field arrows keep the class parent; method-local helpers are skipped above.
                    ElementIdentifier parent = typeParent == null ? moduleIdentifier : typeParent;
                    visitVariableDeclarator(node, parent, path);
                }
            }
            default -> {
                // continue walking — do not treat bare arrow_function / function as functions
                // (that would count anonymous callbacks passed as arguments)
            }
        }

        ElementIdentifier nextTypeParent = typeParent;
        if ("class_declaration".equals(type) || "abstract_class_declaration".equals(type) || "interface_declaration".equals(type)) {
            String name = childTextByField(node, "name");
            if (name != null) {
                Type parentType = "interface_declaration".equals(type) ? Type.INTERFACE : Type.CLASS;
                nextTypeParent = new ElementIdentifier(name, path, parentType);
            }
        }

        boolean nextInsideFunctionBody = insideFunctionBody || isFunctionBodyRoot(type);
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            visitNode(node.getNamedChild(i), moduleIdentifier, path, nextTypeParent, nextInsideFunctionBody);
        }
    }

    private static boolean isFunctionBodyRoot(String type) {
        return "function_declaration".equals(type) || "generator_function_declaration".equals(type) || "method_definition".equals(type) || "arrow_function"
                .equals(type) || "function_expression".equals(type) || "function".equals(type);
    }

    private void visitClassLike(TSNode node, ElementIdentifier moduleIdentifier, String path) {
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        List<String> inherits = collectInherits(node);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        addClassElement(name, path, moduleIdentifier, inherits, startLine, endLine);
    }

    private void visitInterface(TSNode node, ElementIdentifier moduleIdentifier, String path) {
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        addInterfaceElement(name, path, moduleIdentifier, startLine, endLine);
    }

    private void visitFunctionDeclaration(TSNode node, ElementIdentifier parentIdentifier, String path, String nodeType) {
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        List<String> callees = collectCalleeNames(node);
        FunctionKind kind = "function_declaration".equals(nodeType) ? FunctionKind.FUNCTION_DECLARATION : FunctionKind.OTHER;
        addFunctionElement(name, path, parentIdentifier, startLine, endLine, callees, kind);
    }

    private void visitMethodDefinition(TSNode node, @Nullable ElementIdentifier typeParent, String path) {
        if (typeParent == null) {
            // Object-literal methods / callbacks — not class/interface members; skip.
            return;
        }
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        List<String> callees = collectCalleeNames(node);
        addFunctionElement(name, path, typeParent, startLine, endLine, callees, FunctionKind.METHOD_DEFINITION);
    }

    private void visitMethodSignature(TSNode node, @Nullable ElementIdentifier typeParent, String path) {
        if (typeParent == null) {
            return;
        }
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        addFunctionElement(name, path, typeParent, startLine, endLine, List.of(), FunctionKind.OTHER);
    }

    private void visitVariableDeclarator(TSNode node, ElementIdentifier parentIdentifier, String path) {
        TSNode value = node.getChildByFieldName("value");
        if (value == null || value.isNull()) {
            return;
        }
        String valueType = value.getType();
        boolean isArrow = "arrow_function".equals(valueType);
        boolean isFunctionExpr = "function_expression".equals(valueType) || "function".equals(valueType);
        if (!isArrow && !isFunctionExpr) {
            return;
        }
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            // Anonymous binding — do not count.
            return;
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        List<String> callees = collectCalleeNames(value);
        FunctionKind kind = isArrow ? FunctionKind.ARROW_VARIABLE_DECLARATOR : FunctionKind.OTHER;
        addFunctionElement(name, path, parentIdentifier, startLine, endLine, callees, kind);
    }

    private void visitImportStatement(TSNode node, String path) {
        String modulePath = null;
        List<String> namedExports = new ArrayList<>();
        boolean hasNamespaceOrDefault = false;

        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String type = child.getType();
            if ("string".equals(type)) {
                modulePath = stripQuotes(textOf(child));
            } else if ("import_clause".equals(type)) {
                ImportClauseParts parts = parseImportClause(child);
                namedExports.addAll(parts.namedExports());
                hasNamespaceOrDefault = parts.hasNamespaceOrDefault();
            }
        }

        if (modulePath == null || modulePath.isBlank()) {
            return;
        }
        List<String> imports = pendingImportsByPath.computeIfAbsent(path, key -> new ArrayList<>());
        if (!namedExports.isEmpty()) {
            for (String exportName : namedExports) {
                imports.add(modulePath + "." + exportName);
            }
        } else if (hasNamespaceOrDefault) {
            imports.add(modulePath);
        } else {
            imports.add(modulePath);
        }
    }

    private ImportClauseParts parseImportClause(TSNode clause) {
        List<String> namedExports = new ArrayList<>();
        boolean hasNamespaceOrDefault = false;
        int childCount = clause.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = clause.getNamedChild(i);
            String type = child.getType();
            if ("identifier".equals(type)) {
                hasNamespaceOrDefault = true;
            } else if ("namespace_import".equals(type)) {
                hasNamespaceOrDefault = true;
            } else if ("named_imports".equals(type)) {
                int specCount = child.getNamedChildCount();
                for (int j = 0; j < specCount; j++) {
                    TSNode spec = child.getNamedChild(j);
                    if (!"import_specifier".equals(spec.getType())) {
                        continue;
                    }
                    String exportName = childTextByField(spec, "name");
                    if (exportName == null) {
                        exportName = firstIdentifierText(spec);
                    }
                    if (exportName != null) {
                        namedExports.add(exportName);
                    }
                }
            }
        }
        return new ImportClauseParts(namedExports, hasNamespaceOrDefault);
    }

    private void visitComment(TSNode node, String path, List<Comment> fileComments) {
        String raw = textOf(node).trim();
        if (raw.isEmpty() || !(raw.startsWith("//") || raw.startsWith("/*"))) {
            return;
        }
        String cleansed = cleanseComment(raw);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        fileComments.add(new Comment(cleansed, startLine, endLine, path));
    }

    private List<String> collectInherits(TSNode classNode) {
        List<String> inherits = new ArrayList<>();
        int childCount = classNode.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = classNode.getNamedChild(i);
            if (!"class_heritage".equals(child.getType())) {
                continue;
            }
            collectTypeNames(child, inherits);
        }
        return inherits;
    }

    private void collectTypeNames(TSNode node, List<String> names) {
        String type = node.getType();
        if ("type_identifier".equals(type) || "identifier".equals(type)) {
            String text = textOf(node);
            if (!text.isBlank() && !names.contains(text)) {
                names.add(text);
            }
            return;
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            collectTypeNames(node.getNamedChild(i), names);
        }
    }

    private List<String> collectCalleeNames(TSNode node) {
        List<String> names = new ArrayList<>();
        collectCalleeNamesRecursive(node, names, true);
        return names;
    }

    private void collectCalleeNamesRecursive(TSNode node, List<String> names, boolean rootOfCurrentFunction) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        if (!rootOfCurrentFunction && isFunctionBodyRoot(type)) {
            // Do not walk nested function bodies; callees there belong to the nested function.
            return;
        }
        if ("call_expression".equals(type)) {
            TSNode function = node.getChildByFieldName("function");
            if (function != null && !function.isNull()) {
                String callee = resolveCalleeName(function);
                if (callee != null && !callee.isBlank() && !names.contains(callee)) {
                    names.add(callee);
                }
            }
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            collectCalleeNamesRecursive(node.getNamedChild(i), names, false);
        }
    }

    private @Nullable String resolveCalleeName(TSNode functionNode) {
        String type = functionNode.getType();
        if ("identifier".equals(type) || "property_identifier".equals(type)) {
            return textOf(functionNode);
        }
        if ("member_expression".equals(type)) {
            TSNode property = functionNode.getChildByFieldName("property");
            if (property != null && !property.isNull()) {
                return textOf(property);
            }
        }
        String text = textOf(functionNode);
        int lastDot = text.lastIndexOf('.');
        return lastDot >= 0 ? text.substring(lastDot + 1) : text;
    }

    private void countErrorAndMissingNodes(TSNode node, String relativePath) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        if (node.isError() || "ERROR".equals(type)) {
            errorNodeCount++;
            int line = lineOf(node.getStartPoint().getRow());
            errorOccurrences.add(new ErrorOccurrence(relativePath, line, sourceLineAt(line)));
        }
        if (node.isMissing()) {
            missingNodeCount++;
        }
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            countErrorAndMissingNodes(node.getChild(i), relativePath);
        }
    }

    private String sourceLineAt(int oneBasedLine) {
        int index = oneBasedLine - 1;
        if (index < 0 || index >= currentSourceLines.length) {
            return "";
        }
        return currentSourceLines[index].trim();
    }

    private void addFunctionElement(String name, String path, ElementIdentifier parentIdentifier, int startLine, int endLine, List<String> calleeNames,
            FunctionKind kind) {
        Element function = new Element(name, path, Type.FUNCTION, parentIdentifier, startLine, endLine);
        for (String callee : calleeNames) {
            function.addCalleeName(callee);
        }
        elementRegistry.addFunction(function);
        String parentName = parentIdentifier.type() == Type.MODULE ? null : parentIdentifier.name();
        extractedFunctions.add(new ExtractedFunction(name, path, startLine, kind, parentName));
    }

    private void addClassElement(String name, String path, ElementIdentifier parentIdentifier, List<String> inherits, int startLine, int endLine) {
        ClassElement classElement = new ClassElement(name, path, parentIdentifier, startLine, endLine, inherits);
        elementRegistry.addClass(classElement);
    }

    private void addInterfaceElement(String name, String path, ElementIdentifier parentIdentifier, int startLine, int endLine) {
        Element interfaceElement = new Element(name, path, Type.INTERFACE, parentIdentifier, startLine, endLine);
        elementRegistry.addInterface(interfaceElement);
    }

    private void addModule(String path) {
        String name = moduleNameFromPath(path);
        String packagePath = path.contains("/") ? path.substring(0, path.lastIndexOf('/') + 1) : "";
        String packageName = addPackage(packagePath);
        ElementIdentifier parentIdentifier = new ElementIdentifier(packageName, packagePath, Type.PACKAGE);
        Element module = new Element(name, path, Type.MODULE, parentIdentifier);
        List<String> imports = pendingImportsByPath.getOrDefault(path, List.of());
        for (String imp : imports) {
            module.addImport(imp);
        }
        elementRegistry.addModule(module);
    }

    private String addPackage(String packagePath) {
        for (PackageElement packageElement : elementRegistry.getPackages()) {
            if (packageElement.getPath().equals(packagePath)) {
                return packageElement.getName();
            }
        }

        String parentPath = resolveParentPath(packagePath);
        if (!parentPath.isEmpty()) {
            String parentName = addPackage(parentPath);
            String packageName = packagePath.substring(parentPath.length(), packagePath.length() - 1);
            ElementIdentifier parentIdentifier = new ElementIdentifier(parentName, parentPath, Type.PACKAGE);
            elementRegistry.addPackage(new PackageElement(packageName, packagePath, parentIdentifier));
            return packageName;
        }
        String packageName = packagePath.isEmpty() ? "" : packagePath.substring(0, packagePath.length() - 1);
        elementRegistry.addPackage(new PackageElement(packageName, packagePath));
        return packageName;
    }

    private static String resolveParentPath(String packagePath) {
        if (packagePath.isEmpty()) {
            return "";
        }
        String withoutTrailingSlash = packagePath.substring(0, packagePath.length() - 1);
        int lastSlash = withoutTrailingSlash.lastIndexOf('/');
        return lastSlash < 0 ? "" : withoutTrailingSlash.substring(0, lastSlash + 1);
    }

    private @Nullable String childTextByField(TSNode node, String fieldName) {
        TSNode child = node.getChildByFieldName(fieldName);
        if (child == null || child.isNull()) {
            return null;
        }
        return textOf(child);
    }

    private @Nullable String firstIdentifierText(TSNode node) {
        String type = node.getType();
        if ("identifier".equals(type) || "property_identifier".equals(type)) {
            return textOf(node);
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            String nested = firstIdentifierText(node.getNamedChild(i));
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private String textOf(TSNode node) {
        int start = node.getStartByte();
        int end = node.getEndByte();
        if (start < 0 || end < start || end > currentSourceBytes.length) {
            return "";
        }
        return new String(currentSourceBytes, start, end - start, StandardCharsets.UTF_8);
    }

    private static int lineOf(int zeroBasedRow) {
        return zeroBasedRow + 1;
    }

    private static String moduleNameFromPath(String path) {
        String fileName = path.contains("/") ? path.substring(path.lastIndexOf('/') + 1) : path;
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? fileName : fileName.substring(0, dot);
    }

    private static String stripQuotes(String value) {
        if (value == null || value.length() < 2) {
            return value;
        }
        char first = value.charAt(0);
        char last = value.charAt(value.length() - 1);
        if ((first == '"' || first == '\'' || first == '`') && first == last) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String cleanseComment(String text) {
        String cleansed = text.replaceAll("^/\\*+|\\*/$", "").trim();
        cleansed = cleansed.replaceAll("(?m)^\\s*\\* ?", "").trim();
        cleansed = cleansed.replaceAll("^//", "").trim();
        cleansed = cleansed.replaceAll("\\s+", " ");
        return cleansed;
    }

    @Override
    protected CommonTokenStream buildTokens(Path absoluteFile, Path relativeFile) {
        throw new UnsupportedOperationException("Tree-sitter extractor does not build ANTLR tokens");
    }

    @Override
    public void extractElements(CommonTokenStream tokens) {
        throw new UnsupportedOperationException("Tree-sitter extractor does not parse ANTLR tokens");
    }

    private record ImportClauseParts(List<String> namedExports, boolean hasNamespaceOrDefault) {
    }
}
