/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.CommonTokenStream;
import org.jspecify.annotations.Nullable;
import org.treesitter.TSLanguage;
import org.treesitter.TSNode;
import org.treesitter.TSParser;
import org.treesitter.TSQuery;
import org.treesitter.TSQueryCursor;
import org.treesitter.TSQueryMatch;
import org.treesitter.TSTree;
import org.treesitter.TSTreeCursor;
import org.treesitter.TreeSitterC;
import org.treesitter.TreeSitterCpp;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Comment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.TreeSitterUnusedCommentExtractor;

/**
 * Tree-sitter based C/C++ structure extractor. Fills the same
 * {@link CppElementStorageRegistry} used by the ANTLR CPP14 path so mappers stay unchanged.
 * <p>
 * Grammar choice: {@code tree-sitter-cpp} for {@code .cpp}/{@code .h} (and other C++ extensions);
 * {@code tree-sitter-c} for pure {@code .c} files, because the C++ grammar often marks valid C as
 * ERROR under C-only constructs. Baseline ANTLR comparison uses the same {@code .cpp}/{@code .h}
 * set; {@code .c} is extra coverage on the tree-sitter side only.
 * <p>
 * Before parsing, {@link CppExportMacroBlanker} replaces common export/attribute macros with spaces
 * of the same length (so byte offsets and line numbers stay stable). The blanked source is used for
 * both parsing and {@code textOf}. Examples: {@code class TINYXML2_LIB XMLText} and
 * {@code TINYXML2_CONSTANT int X = 1;}.
 */
@Deterministic
public final class TreeSitterCppElementExtractor extends ElementExtractor {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    public record ErrorOccurrence(String relativePath, int line, String sourceLine) {
    }

    public record ExtractedSymbol(String name, String relativePath, int startLine, @Nullable String parentName) {
        public String key() {
            return relativePath + "::" + (parentName == null ? "" : parentName + ".") + name;
        }
    }

    private final CppElementStorageRegistry elementRegistry;
    private final LinkedHashMap<String, List<String>> pendingIncludesByPath = new LinkedHashMap<>();
    private final List<ErrorOccurrence> errorOccurrences = new ArrayList<>();
    private final List<ExtractedSymbol> extractedFunctions = new ArrayList<>();
    private final List<ExtractedSymbol> extractedClasses = new ArrayList<>();
    private final List<ExtractedSymbol> extractedVariables = new ArrayList<>();
    private final List<ExtractedSymbol> extractedNamespaces = new ArrayList<>();
    private final List<Comment> extractedComments = new ArrayList<>();

    private int errorNodeCount;
    private int missingNodeCount;
    private int filesWithErrorNodes;
    private long parseNanos;
    private long walkNanos;
    private long commentMatchNanos;
    private long errorCountNanos;
    private long visitNanos;
    private byte[] currentSourceBytes = new byte[0];
    private String currentSourceText = "";
    private String @Nullable [] currentSourceLines;

    public TreeSitterCppElementExtractor() {
        this(new CppElementStorageRegistry());
    }

    public TreeSitterCppElementExtractor(CppElementStorageRegistry elementRegistry) {
        super(new TreeSitterUnusedCommentExtractor(elementRegistry));
        this.elementRegistry = elementRegistry;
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

    public List<ErrorOccurrence> getErrorOccurrences() {
        return Collections.unmodifiableList(errorOccurrences);
    }

    public List<ExtractedSymbol> getExtractedFunctions() {
        return Collections.unmodifiableList(extractedFunctions);
    }

    public List<ExtractedSymbol> getExtractedClasses() {
        return Collections.unmodifiableList(extractedClasses);
    }

    public List<ExtractedSymbol> getExtractedVariables() {
        return Collections.unmodifiableList(extractedVariables);
    }

    public List<ExtractedSymbol> getExtractedNamespaces() {
        return Collections.unmodifiableList(extractedNamespaces);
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

    public long getCommentMatchMillis() {
        return commentMatchNanos / 1_000_000L;
    }

    public long getErrorCountMillis() {
        return errorCountNanos / 1_000_000L;
    }

    public long getVisitMillis() {
        return visitNanos / 1_000_000L;
    }

    @Override
    public CppElementStorageRegistry getElements() {
        return new CppElementStorageRegistry(elementRegistry);
    }

    @Override
    protected List<Path> getFiles(String directoryPath) {
        Path dir = Path.of(directoryPath);
        List<Path> cppFiles = new ArrayList<>();
        try (var files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString().toLowerCase();
                // Same baseline as ANTLR (.cpp/.h), plus .c (handled with tree-sitter-c).
                if (name.endsWith(".cpp") || name.endsWith(".h") || name.endsWith(".c")) {
                    cppFiles.add(file);
                }
            }
        } catch (IOException e) {
            logger.error("I/O operation failed", e);
        }
        cppFiles.sort(Path::compareTo);
        return cppFiles;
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
        commentMatchNanos = 0L;
        errorCountNanos = 0L;
        visitNanos = 0L;
        pendingIncludesByPath.clear();
        errorOccurrences.clear();
        extractedFunctions.clear();
        extractedClasses.clear();
        extractedVariables.clear();
        extractedNamespaces.clear();
        extractedComments.clear();

        if (files.isEmpty()) {
            return;
        }

        TSParser cppParser;
        TSParser cParser;
        TSQuery cppErrorQuery;
        TSQuery cErrorQuery;
        try {
            TSLanguage cppLanguage = new TreeSitterCpp();
            cppParser = new TSParser();
            cppParser.setLanguage(cppLanguage);
            cppErrorQuery = new TSQuery(cppLanguage, "(ERROR) @e");
            TSLanguage cLanguage = new TreeSitterC();
            cParser = new TSParser();
            cParser.setLanguage(cLanguage);
            cErrorQuery = new TSQuery(cLanguage, "(ERROR) @e");
        } catch (UnsatisfiedLinkError | ExceptionInInitializerError | RuntimeException e) {
            logger.warn("Tree-sitter C/C++ native library unavailable; skipping extraction for {}", directoryPath, e);
            return;
        }

        TSQueryCursor errorCursor = new TSQueryCursor();
        for (Path file : files) {
            Path absolute = file.toAbsolutePath().normalize();
            Path relative = root.relativize(absolute);
            boolean pureC = absolute.getFileName().toString().toLowerCase().endsWith(".c");
            extractFile(pureC ? cParser : cppParser, pureC ? cErrorQuery : cppErrorQuery, errorCursor, absolute, relative);
        }

        long commentStarted = System.nanoTime();
        if (!extractedComments.isEmpty()) {
            elementRegistry.addComments(new ArrayList<>(extractedComments));
        }
        commentMatchNanos += System.nanoTime() - commentStarted;
    }

    private void extractFile(TSParser parser, TSQuery errorQuery, TSQueryCursor errorCursor, Path absoluteFile, Path relativeFile) {
        String relativePath = relativeFile.toString().replace('\\', '/');
        try {
            currentSourceBytes = Files.readAllBytes(absoluteFile);
        } catch (IOException e) {
            logger.error("Failed to read {}", absoluteFile, e);
            return;
        }
        String rawSource = new String(currentSourceBytes, StandardCharsets.UTF_8);
        String source = CppExportMacroBlanker.blankExportMacros(rawSource);
        if (source != rawSource) {
            currentSourceBytes = source.getBytes(StandardCharsets.UTF_8);
        }
        currentSourceText = source;
        currentSourceLines = null;

        long parseStarted = System.nanoTime();
        TSTree tree = parser.parseString(null, source);
        TSNode root = tree.getRootNode();
        parseNanos += System.nanoTime() - parseStarted;

        long walkStarted = System.nanoTime();
        if (root.hasError()) {
            long errorStarted = System.nanoTime();
            filesWithErrorNodes++;
            countErrorNodesWithQuery(errorQuery, errorCursor, root, relativePath);
            errorCountNanos += System.nanoTime() - errorStarted;
        }

        ElementIdentifier fileIdentifier = new ElementIdentifier(fileNameFromPath(relativePath), relativePath, Type.FILE);
        List<Comment> fileComments = new ArrayList<>();
        long visitStarted = System.nanoTime();
        visitNode(root, fileIdentifier, relativePath, fileIdentifier, false, false, fileComments);
        visitNanos += System.nanoTime() - visitStarted;
        addFile(fileIdentifier);
        extractedComments.addAll(fileComments);
        walkNanos += System.nanoTime() - walkStarted;
    }

    /**
     * @param insideFunctionBody   true under any function_definition / lambda
     * @param functionBodyTopLevel true only for direct children of the function's compound body —
     *                             matches ANTLR {@code visitFunctionBody}, which does not descend into
     *                             nested if/for/while blocks when collecting locals
     */
    private void visitNode(TSNode node, ElementIdentifier fileIdentifier, String path, ElementIdentifier structuralParent, boolean insideFunctionBody,
            boolean functionBodyTopLevel, List<Comment> fileComments) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        ElementIdentifier nextStructuralParent = structuralParent;
        boolean nextInsideFunctionBody = insideFunctionBody;
        boolean nextFunctionBodyTopLevel = false;

        switch (type) {
            case "comment" -> {
                visitComment(node, path, fileComments);
                return;
            }
            case "preproc_include" -> {
                visitInclude(node, path);
                return;
            }
            case "preproc_def", "preproc_function_def", "enum_specifier" -> {
                return;
            }
            case "namespace_definition" -> {
                ElementIdentifier namespaceId = visitNamespace(node, structuralParent, path);
                if (namespaceId != null) {
                    nextStructuralParent = namespaceId;
                }
            }
            case "class_specifier", "struct_specifier", "union_specifier" -> {
                // Only real definitions (with a body) become classes. Forward decls / elaborated
                // types (class Foo; struct tm t; typedef struct Node Node;) must not.
                if (hasBodyField(node)) {
                    ElementIdentifier classId = visitClassLike(node, structuralParent, path);
                    if (classId != null) {
                        nextStructuralParent = classId;
                    }
                }
            }
            case "function_definition" -> {
                if (!insideFunctionBody) {
                    ElementIdentifier functionId = visitFunctionDefinition(node, structuralParent, path);
                    if (functionId != null) {
                        nextStructuralParent = functionId;
                    }
                    // Walk body top-level statements only. Skip re-walking the declarator AST (name already taken).
                    TSNode body = node.getChildByFieldName("body");
                    if (body != null && !body.isNull()) {
                        visitFunctionBodyStatements(body, fileIdentifier, path, nextStructuralParent, fileComments);
                    }
                    return;
                }
                nextInsideFunctionBody = true;
            }
            case "declaration", "field_declaration" -> {
                // Class/namespace/file scope always; function locals only at body top-level (ANTLR parity).
                if (!insideFunctionBody || functionBodyTopLevel) {
                    visitDeclarationLike(node, structuralParent, path);
                }
            }
            default -> {
                // continue walking
            }
        }

        if (isFunctionBodyRoot(type)) {
            nextInsideFunctionBody = true;
        }

        // Inside nested function-body regions, skip expression-only subtrees (huge JNI savings on redis).
        if (nextInsideFunctionBody && !nextFunctionBodyTopLevel && isSkippableNestedFunctionNoise(type)) {
            return;
        }

        visitNamedChildren(node, fileIdentifier, path, nextStructuralParent, nextInsideFunctionBody, nextFunctionBodyTopLevel, fileComments);
    }

    /**
     * Walk named children via {@link TSTreeCursor} (O(n) siblings) instead of
     * {@code getNamedChild(i)} (O(i) per call in tree-sitter).
     */
    private void visitNamedChildren(TSNode node, ElementIdentifier fileIdentifier, String path, ElementIdentifier structuralParent, boolean insideFunctionBody,
            boolean functionBodyTopLevel, List<Comment> fileComments) {
        TSTreeCursor cursor = new TSTreeCursor(node);
        if (!cursor.gotoFirstChild()) {
            return;
        }
        do {
            TSNode child = cursor.currentNode();
            if (child.isNamed()) {
                visitNode(child, fileIdentifier, path, structuralParent, insideFunctionBody, functionBodyTopLevel, fileComments);
            }
        } while (cursor.gotoNextSibling());
    }

    /**
     * Nodes that cannot introduce declarations / nested types / comments we care about once we are
     * already past function-body top-level statements.
     */
    private static boolean isSkippableNestedFunctionNoise(String type) {
        return switch (type) {
            case "expression_statement", "return_statement", "break_statement", "continue_statement", "goto_statement", "co_return_statement", "throw_statement", "call_expression", "binary_expression", "unary_expression", "assignment_expression", "update_expression", "subscript_expression", "field_expression", "conditional_expression", "cast_expression", "sizeof_expression", "alignof_expression", "offsetof_expression", "parenthesized_expression", "argument_list", "initializer_list", "init_declarator", "pointer_expression", "number_literal", "string_literal", "char_literal", "concatenated_string", "true", "false", "null", "nullptr", "identifier", "field_identifier", "primitive_type", "type_identifier", "sized_type_specifier", "storage_class_specifier", "type_qualifier" -> true;
            default -> false;
        };
    }

    private void visitFunctionBodyStatements(TSNode body, ElementIdentifier fileIdentifier, String path, ElementIdentifier functionParent,
            List<Comment> fileComments) {
        // body is typically compound_statement; its named children are top-level statements.
        TSNode compound = "compound_statement".equals(body.getType()) ? body : body;
        visitNamedChildren(compound, fileIdentifier, path, functionParent, true, true, fileComments);
    }

    private static boolean hasBodyField(TSNode node) {
        TSNode body = node.getChildByFieldName("body");
        return body != null && !body.isNull();
    }

    private static boolean isFunctionBodyRoot(String type) {
        return "function_definition".equals(type) || "lambda_expression".equals(type);
    }

    private @Nullable ElementIdentifier visitNamespace(TSNode node, ElementIdentifier parentIdentifier, String path) {
        String name = "anonymous";
        TSNode nameNode = node.getChildByFieldName("name");
        if (nameNode != null && !nameNode.isNull()) {
            String text = textOf(nameNode).trim();
            if (!text.isBlank()) {
                name = text;
            }
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        ElementIdentifier identifier = new ElementIdentifier(name, path, Type.NAMESPACE);
        Element namespace = new Element(identifier, parentIdentifier, startLine, endLine);
        elementRegistry.addNamespace(namespace);
        extractedNamespaces.add(new ExtractedSymbol(name, path, startLine, parentIdentifier.type() == Type.FILE ? null : parentIdentifier.name()));
        return identifier;
    }

    private @Nullable ElementIdentifier visitClassLike(TSNode node, ElementIdentifier parentIdentifier, String path) {
        String name = null;
        TSNode nameNode = node.getChildByFieldName("name");
        if (nameNode != null && !nameNode.isNull()) {
            String text = textOf(nameNode).trim();
            if (!text.isBlank()) {
                name = text;
            }
        }
        // Distinct per definition so multiple anonymous structs in one file do not share an identifier
        // (shared IDs make the mapper recurse forever via getContentOfIdentifier).
        if (name == null) {
            name = "anonymous@" + lineOf(node.getStartPoint().getRow());
        }
        List<String> inherits = collectInherits(node);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        ElementIdentifier identifier = new ElementIdentifier(name, path, Type.CLASS);
        ClassElement classElement = new ClassElement(identifier, parentIdentifier, startLine, endLine, inherits);
        elementRegistry.addClass(classElement);
        extractedClasses.add(new ExtractedSymbol(name, path, startLine, parentIdentifier.type() == Type.FILE ? null : parentIdentifier.name()));
        return identifier;
    }

    private @Nullable ElementIdentifier visitFunctionDefinition(TSNode node, ElementIdentifier parentIdentifier, String path) {
        TSNode declarator = node.getChildByFieldName("declarator");
        if (declarator == null || declarator.isNull()) {
            return null;
        }
        // Name only (Java/TS/Python style): unwrap pointer/reference wrappers, take function_declarator's
        // "declarator" field — no "*", "&", parameter list, or trailing const.
        String name = extractFunctionName(declarator);
        if (name == null || name.isBlank()) {
            return null;
        }
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        // ANTLR CPP14 extractor does not collect callees; skip the extra AST walk for parity and speed.
        ElementIdentifier identifier = new ElementIdentifier(name, path, Type.FUNCTION);
        Element function = new Element(identifier, parentIdentifier, startLine, endLine);
        elementRegistry.addFunction(function);
        extractedFunctions.add(new ExtractedSymbol(name, path, startLine, parentIdentifier.type() == Type.FILE ? null : parentIdentifier.name()));
        return identifier;
    }

    /**
     * Unwraps {@code pointer_declarator} / {@code reference_declarator} (and nested /
     * {@code parenthesized_declarator}) to the {@code function_declarator}, then returns the text of
     * its {@code declarator} field (e.g. {@code StrPair::ParseText}, {@code operator<<}, {@code main}).
     */
    private @Nullable String extractFunctionName(TSNode declarator) {
        TSNode functionDeclarator = findFunctionDeclarator(declarator);
        if (functionDeclarator == null) {
            return null;
        }
        TSNode nameNode = functionDeclarator.getChildByFieldName("declarator");
        if (nameNode == null || nameNode.isNull()) {
            return null;
        }
        return WHITESPACE.matcher(textOf(nameNode).trim()).replaceAll("");
    }

    private static @Nullable TSNode findFunctionDeclarator(TSNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        String type = node.getType();
        if ("function_declarator".equals(type)) {
            return node;
        }
        if ("pointer_declarator".equals(type) || "reference_declarator".equals(type) || "parenthesized_declarator".equals(type)) {
            TSNode inner = node.getChildByFieldName("declarator");
            if (inner != null && !inner.isNull()) {
                return findFunctionDeclarator(inner);
            }
            // Some bindings omit the field name on reference_declarator — scan all children.
            return findFunctionDeclaratorAmongChildren(node);
        }
        return findFunctionDeclaratorAmongChildren(node);
    }

    private static @Nullable TSNode findFunctionDeclaratorAmongChildren(TSNode node) {
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode found = findFunctionDeclarator(node.getChild(i));
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private void visitDeclarationLike(TSNode node, ElementIdentifier parentIdentifier, String path) {
        // Skip pure function / method declarations (no body); ANTLR only stores function_definition.
        if (declaratorLooksLikeFunction(node)) {
            return;
        }
        // Nested types are handled when walking class_specifier/struct_specifier children.
        String dataType = resolveDeclarationType(node);
        List<TSNode> declarators = collectDeclarators(node);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        for (TSNode declarator : declarators) {
            if (containsFunctionDeclarator(declarator)) {
                continue;
            }
            String varName = WHITESPACE.matcher(textOf(declarator)).replaceAll("");
            if (varName.isBlank()) {
                continue;
            }
            // ANTLR stores pointer stars on the variable name (e.g. *ownedCar).
            VariableElement variable = new VariableElement(varName, path, dataType, parentIdentifier, startLine, endLine);
            elementRegistry.addVariable(variable);
            extractedVariables.add(new ExtractedSymbol(varName, path, startLine, parentIdentifier.type() == Type.FILE ? null : parentIdentifier.name()));
        }
    }

    private void visitInclude(TSNode node, String path) {
        String includeText = textOf(node).trim();
        String pathPart = null;
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String type = child.getType();
            if ("string_literal".equals(type) || "system_lib_string".equals(type)) {
                pathPart = textOf(child).trim();
                break;
            }
        }
        if (pathPart == null || pathPart.isBlank()) {
            // Fallback: "#include <foo>" / "#include \"foo\""
            int idx = includeText.indexOf("include");
            if (idx >= 0) {
                pathPart = includeText.substring(idx + "include".length()).trim();
            }
        }
        if (pathPart == null || pathPart.isBlank()) {
            return;
        }
        List<String> includes = pendingIncludesByPath.computeIfAbsent(path, key -> new ArrayList<>());
        includes.add(pathPart);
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
            if (!"base_class_clause".equals(child.getType())) {
                continue;
            }
            int baseCount = child.getNamedChildCount();
            for (int j = 0; j < baseCount; j++) {
                TSNode base = child.getNamedChild(j);
                String baseType = base.getType();
                // tree-sitter-cpp 0.23.4: clause children are access_specifier + type_identifier
                // (or base_class_specifier in some versions).
                if ("access_specifier".equals(baseType)) {
                    continue;
                }
                if ("base_class_specifier".equals(baseType) || "type_identifier".equals(baseType) || "qualified_identifier".equals(baseType) || "template_type"
                        .equals(baseType)) {
                    String baseText = textOf(base).replaceAll("\\s+", "");
                    baseText = baseText.replaceFirst("^(public|private|protected)", "");
                    if (!baseText.isBlank() && !inherits.contains(baseText)) {
                        inherits.add(baseText);
                    }
                }
            }
        }
        return inherits;
    }

    private String resolveDeclarationType(TSNode node) {
        TSNode typeNode = node.getChildByFieldName("type");
        if (typeNode != null && !typeNode.isNull()) {
            return textOf(typeNode).replaceAll("\\s+", "");
        }
        StringBuilder builder = new StringBuilder();
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String type = child.getType();
            if ("type_qualifier".equals(type) || "type_identifier".equals(type) || "primitive_type".equals(type) || "sized_type_specifier".equals(
                    type) || "qualified_identifier".equals(type) || "template_type".equals(type) || "struct_specifier".equals(type) || "class_specifier".equals(
                            type) || "enum_specifier".equals(type)) {
                // Skip nested type definitions used as the declaration itself.
                if (("struct_specifier".equals(type) || "class_specifier".equals(type)) && node.getChildByFieldName("declarator") == null) {
                    continue;
                }
                builder.append(textOf(child).replaceAll("\\s+", ""));
            }
        }
        return builder.toString();
    }

    private List<TSNode> collectDeclarators(TSNode node) {
        List<TSNode> declarators = new ArrayList<>();
        TSNode single = node.getChildByFieldName("declarator");
        if (single != null && !single.isNull()) {
            if ("init_declarator".equals(single.getType())) {
                TSNode inner = single.getChildByFieldName("declarator");
                if (inner != null && !inner.isNull()) {
                    declarators.add(inner);
                } else {
                    declarators.add(single);
                }
            } else {
                declarators.add(single);
            }
            return declarators;
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            if ("init_declarator".equals(child.getType())) {
                TSNode inner = child.getChildByFieldName("declarator");
                declarators.add(inner != null && !inner.isNull() ? inner : child);
            } else if ("pointer_declarator".equals(child.getType()) || "array_declarator".equals(child.getType()) || "identifier".equals(child
                    .getType()) || "field_identifier".equals(child.getType())) {
                declarators.add(child);
            }
        }
        return declarators;
    }

    private boolean declaratorLooksLikeFunction(TSNode node) {
        TSNode declarator = node.getChildByFieldName("declarator");
        if (declarator != null && !declarator.isNull() && containsFunctionDeclarator(declarator)) {
            return true;
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            if (containsFunctionDeclarator(node.getNamedChild(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean containsFunctionDeclarator(TSNode node) {
        if (node.isNull()) {
            return false;
        }
        String type = node.getType();
        if ("function_declarator".equals(type)) {
            return true;
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            if (containsFunctionDeclarator(node.getNamedChild(i))) {
                return true;
            }
        }
        return false;
    }

    private void countErrorNodesWithQuery(TSQuery errorQuery, TSQueryCursor errorCursor, TSNode root, String relativePath) {
        errorCursor.exec(errorQuery, root);
        var matches = errorCursor.getMatches();
        while (matches.hasNext()) {
            TSQueryMatch match = matches.next();
            errorNodeCount++;
            if (errorOccurrences.size() >= 200) {
                continue;
            }
            // Capture node 0 is the ERROR.
            if (match.getCaptures() != null && match.getCaptures().length > 0) {
                TSNode errorNode = match.getCaptures()[0].getNode();
                int line = lineOf(errorNode.getStartPoint().getRow());
                errorOccurrences.add(new ErrorOccurrence(relativePath, line, ""));
            }
        }
    }

    private void addFile(ElementIdentifier fileIdentifier) {
        Element file = new Element(fileIdentifier);
        List<String> includes = pendingIncludesByPath.getOrDefault(fileIdentifier.path(), List.of());
        for (String include : includes) {
            file.addImport(include);
        }
        elementRegistry.addFile(file);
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

    private static String fileNameFromPath(String path) {
        String fileName = path.contains("/") ? path.substring(path.lastIndexOf('/') + 1) : path;
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? fileName : fileName.substring(0, dot);
    }

    private static String cleanseComment(String text) {
        String cleansed = text.replaceAll("^/\\*+|\\*/$", "").trim();
        cleansed = cleansed.replaceAll("(?m)^\\s*\\* ?", "").trim();
        cleansed = cleansed.replaceAll("(?m)^\\s*// ?", "").trim();
        cleansed = cleansed.replaceAll("[\\r\\n]+", " ");
        return cleansed.trim();
    }

    @Override
    protected CommonTokenStream buildTokens(Path absoluteFile, Path relativeFile) {
        throw new UnsupportedOperationException("Tree-sitter C/C++ extractor does not build ANTLR tokens");
    }

    @Override
    public void extractElements(CommonTokenStream tokens) {
        throw new UnsupportedOperationException("Tree-sitter C/C++ extractor does not parse ANTLR tokens");
    }
}
