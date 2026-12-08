/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python;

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
import org.treesitter.TSQuery;
import org.treesitter.TSQueryCursor;
import org.treesitter.TSQueryMatch;
import org.treesitter.TSTree;
import org.treesitter.TSTreeCursor;
import org.treesitter.TreeSitterPython;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Comment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.PackageElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.VariableElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.TreeSitterUnusedCommentExtractor;

/**
 * Tree-sitter based Python structure extractor. Fills the same
 * {@link Python3ElementStorageRegistry} used by the ANTLR Python3 path so mappers stay unchanged.
 * <p>
 * <b>A – Parity with ANTLR</b> for modules, packages (directory path, not {@code __init__.py}),
 * classes (including decorated and nested; inherits = raw superclass argument texts), functions
 * (including decorated and nested defs), imports ({@code abc.ABC} format), callees (same body walk
 * semantics as ANTLR, including calls inside nested defs counted on the outer function), comments
 * and docstrings (same cleansing; matching via the registry's {@code Python3CommentMatcher}), and
 * equal-length {@code =} assignments (dotted names, literal type inference). Decorators and
 * lambdas are not stored.
 * <p>
 * <b>B – Improvements over ANTLR</b> (tree-sitter only):
 * <ol>
 * <li><b>B1</b> {@code async def} (including decorated async) is stored like a normal function.</li>
 * <li><b>B2</b> Tuple unpacking with a call RHS ({@code a, b = f()}) or mismatched LHS/RHS lengths
 * never throws; each target name is stored as a variable with type {@code any}.</li>
 * <li><b>B3</b> Annotated assignments with a value ({@code x: int = 5}) use the annotation as the
 * type. Annotated-only class fields ({@code id: int}, e.g. dataclass fields) are stored as class
 * variables with the annotation as type.</li>
 * <li><b>B4</b> Modern syntax ({@code match}, walrus, type hints, f-strings, Python 3.12 type
 * parameters) must not cause ERROR nodes or drop surrounding elements; walrus and match targets
 * are not stored as variables.</li>
 * <li><b>B5</b> At module and class level, descend into {@code if}/{@code elif}/{@code else},
 * {@code try}/{@code except}/{@code finally}, {@code with}, {@code for} and {@code while} blocks to
 * collect imports, classes and functions defined there (parent = enclosing module/class). Variables
 * inside those blocks remain excluded (ANTLR parity).</li>
 * </ol>
 */
@Deterministic
public final class TreeSitterPythonElementExtractor extends ElementExtractor {

    public record ErrorOccurrence(String relativePath, int line, String sourceLine) {
    }

    public record ExtractedSymbol(String name, String relativePath, int startLine, @Nullable String parentName) {
        public String key() {
            return relativePath + "::" + (parentName == null ? "" : parentName + ".") + name;
        }
    }

    private final Python3ElementStorageRegistry elementRegistry;
    private final LinkedHashMap<String, List<String>> pendingImportsByPath = new LinkedHashMap<>();
    private final List<ErrorOccurrence> errorOccurrences = new ArrayList<>();
    private final List<ExtractedSymbol> extractedFunctions = new ArrayList<>();
    private final List<ExtractedSymbol> extractedClasses = new ArrayList<>();
    private final List<ExtractedSymbol> extractedVariables = new ArrayList<>();
    private final List<ExtractedSymbol> extractedAsyncFunctions = new ArrayList<>();
    private final List<Comment> extractedComments = new ArrayList<>();

    private int errorNodeCount;
    private int filesWithErrorNodes;
    /** B2: variables stored as type {@code any} from unpacking (call RHS or length mismatch). */
    private int unpackingAsAnyVariableCount;
    /** B3: annotated assignments that have a value ({@code x: int = 5}). */
    private int annotatedAssignmentCount;
    /** B3: annotated-only class fields ({@code id: int}). */
    private int annotatedOnlyClassFieldCount;
    /** B5: imports found inside module/class-level control-flow blocks. */
    private int controlFlowImportCount;
    /** B5: classes found inside module/class-level control-flow blocks. */
    private int controlFlowClassCount;
    /** B5: functions found inside module/class-level control-flow blocks. */
    private int controlFlowFunctionCount;
    private long parseNanos;
    private long walkNanos;
    private byte[] currentSourceBytes = new byte[0];
    private String[] currentSourceLines = new String[0];

    public TreeSitterPythonElementExtractor() {
        this(new Python3ElementStorageRegistry());
    }

    public TreeSitterPythonElementExtractor(Python3ElementStorageRegistry elementRegistry) {
        super(new TreeSitterUnusedCommentExtractor(elementRegistry));
        this.elementRegistry = elementRegistry;
    }

    public int getErrorNodeCount() {
        return errorNodeCount;
    }

    public int getFilesWithParseErrors() {
        return filesWithErrorNodes;
    }

    public int getUnpackingAsAnyVariableCount() {
        return unpackingAsAnyVariableCount;
    }

    public int getAnnotatedAssignmentCount() {
        return annotatedAssignmentCount;
    }

    public int getAnnotatedOnlyClassFieldCount() {
        return annotatedOnlyClassFieldCount;
    }

    public int getControlFlowImportCount() {
        return controlFlowImportCount;
    }

    public int getControlFlowClassCount() {
        return controlFlowClassCount;
    }

    public int getControlFlowFunctionCount() {
        return controlFlowFunctionCount;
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

    public List<ExtractedSymbol> getExtractedAsyncFunctions() {
        return Collections.unmodifiableList(extractedAsyncFunctions);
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

    /**
     * Parses a single file using {@code relativePath} (forward slashes) as the stored element path,
     * matching ANTLR {@code CharStreams.fromPath} source-name behaviour used by unit tests.
     */
    public void extractSingleRelativeFile(String relativePath) {
        String normalized = relativePath.replace('\\', '/');
        Path absolute = Path.of(relativePath).toAbsolutePath().normalize();
        pendingImportsByPath.clear();
        errorOccurrences.clear();
        extractedFunctions.clear();
        extractedClasses.clear();
        extractedVariables.clear();
        extractedAsyncFunctions.clear();
        extractedComments.clear();
        errorNodeCount = 0;
        filesWithErrorNodes = 0;
        unpackingAsAnyVariableCount = 0;
        annotatedAssignmentCount = 0;
        annotatedOnlyClassFieldCount = 0;
        controlFlowImportCount = 0;
        controlFlowClassCount = 0;
        controlFlowFunctionCount = 0;
        parseNanos = 0L;
        walkNanos = 0L;

        TSParser parser;
        TSQuery errorQuery;
        try {
            TSLanguage language = new TreeSitterPython();
            parser = new TSParser();
            parser.setLanguage(language);
            errorQuery = new TSQuery(language, "(ERROR) @e");
        } catch (UnsatisfiedLinkError | ExceptionInInitializerError | RuntimeException e) {
            logger.warn("Tree-sitter Python native library unavailable; skipping {}", relativePath, e);
            return;
        }
        TSQueryCursor errorCursor = new TSQueryCursor();
        extractFile(parser, errorQuery, errorCursor, absolute, Path.of(normalized));
        if (!extractedComments.isEmpty()) {
            elementRegistry.addComments(new ArrayList<>(extractedComments));
        }
    }

    @Override
    public Python3ElementStorageRegistry getElements() {
        return new Python3ElementStorageRegistry(elementRegistry);
    }

    @Override
    protected List<Path> getFiles(String directoryPath) {
        Path dir = Path.of(directoryPath);
        List<Path> pythonFiles = new ArrayList<>();
        try (var files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (file.toString().endsWith(".py")) {
                    pythonFiles.add(file);
                }
            }
        } catch (IOException e) {
            logger.error("I/O operation failed", e);
        }
        return pythonFiles;
    }

    @Override
    public void extract(String directoryPath) {
        Path root = Path.of(directoryPath).toAbsolutePath().normalize();
        List<Path> files = getFiles(directoryPath);
        errorNodeCount = 0;
        filesWithErrorNodes = 0;
        unpackingAsAnyVariableCount = 0;
        annotatedAssignmentCount = 0;
        annotatedOnlyClassFieldCount = 0;
        controlFlowImportCount = 0;
        controlFlowClassCount = 0;
        controlFlowFunctionCount = 0;
        parseNanos = 0L;
        walkNanos = 0L;
        pendingImportsByPath.clear();
        errorOccurrences.clear();
        extractedFunctions.clear();
        extractedClasses.clear();
        extractedVariables.clear();
        extractedAsyncFunctions.clear();
        extractedComments.clear();

        if (files.isEmpty()) {
            return;
        }

        TSParser parser;
        TSQuery errorQuery;
        try {
            TSLanguage language = new TreeSitterPython();
            parser = new TSParser();
            parser.setLanguage(language);
            errorQuery = new TSQuery(language, "(ERROR) @e");
        } catch (UnsatisfiedLinkError | ExceptionInInitializerError | RuntimeException e) {
            logger.warn("Tree-sitter Python native library unavailable; skipping extraction for {}", directoryPath, e);
            return;
        }

        TSQueryCursor errorCursor = new TSQueryCursor();
        for (Path file : files) {
            Path absolute = file.toAbsolutePath().normalize();
            Path relative = root.relativize(absolute);
            extractFile(parser, errorQuery, errorCursor, absolute, relative);
        }
        if (!extractedComments.isEmpty()) {
            elementRegistry.addComments(new ArrayList<>(extractedComments));
        }
    }

    private void extractFile(TSParser parser, TSQuery errorQuery, TSQueryCursor errorCursor, Path absoluteFile, Path relativeFile) {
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
            filesWithErrorNodes++;
            countErrorNodesWithQuery(errorQuery, errorCursor, root, relativePath);
        }

        ElementIdentifier moduleIdentifier = new ElementIdentifier(moduleNameFromPath(relativePath), relativePath, Type.MODULE);
        List<Comment> fileComments = new ArrayList<>();
        // Comments are grammar extras — collect via full child walk (not named-only cursor).
        collectCommentsAndDocstrings(root, relativePath, fileComments);
        visitNamedChildren(root, moduleIdentifier, relativePath);
        addModule(relativePath);
        extractedComments.addAll(fileComments);
        walkNanos += System.nanoTime() - walkStarted;
    }

    private void collectCommentsAndDocstrings(TSNode node, String path, List<Comment> fileComments) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        if ("comment".equals(type)) {
            visitComment(node, path, fileComments);
        } else if ("string".equals(type) || "concatenated_string".equals(type)) {
            visitPossibleDocstring(node, path, fileComments);
        }
        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            collectCommentsAndDocstrings(node.getChild(i), path, fileComments);
        }
    }

    private void visitNamedChildren(TSNode node, ElementIdentifier parent, String path) {
        TSTreeCursor cursor = new TSTreeCursor(node);
        if (!cursor.gotoFirstChild()) {
            return;
        }
        do {
            TSNode child = cursor.currentNode();
            if (child.isNamed()) {
                visitNode(child, parent, path);
            }
        } while (cursor.gotoNextSibling());
    }

    private void visitNode(TSNode node, ElementIdentifier parent, String path) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        switch (type) {
            case "import_statement" -> visitImportStatement(node, path);
            case "import_from_statement" -> visitImportFromStatement(node, path);
            case "class_definition" -> visitClassDefinition(node, parent, path);
            case "function_definition" -> visitFunctionDefinition(node, parent, path);
            case "decorated_definition" -> visitDecoratedDefinition(node, parent, path);
            case "assignment" -> visitAssignment(node, parent, path);
            case "expression_statement" -> visitExpressionStatement(node, parent, path);
            case "if_statement", "for_statement", "while_statement", "try_statement", "with_statement" -> {
                // B5: at module/class level, collect imports/classes/functions inside control flow.
                // Inside functions, skip (ANTLR parity); variables in these blocks stay excluded.
                if (parent.type() == Type.MODULE || parent.type() == Type.CLASS) {
                    visitControlFlowStructure(node, parent, path);
                }
            }
            case "lambda", "named_expression", "match_statement", "assert_statement", "return_statement", "raise_statement", "pass_statement", "break_statement", "continue_statement", "global_statement", "nonlocal_statement", "delete_statement", "future_import_statement", "print_statement", "exec_statement", "type_alias_statement", "type", "type_parameter" -> {
                // B4: do not store walrus/match targets. Type hints / type parameters ignored.
            }
            default -> visitNamedChildren(node, parent, path);
        }
    }

    /**
     * B5: walk control-flow / clause / block nodes for imports, classes and functions only.
     */
    private void visitControlFlowStructure(TSNode node, ElementIdentifier parent, String path) {
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            visitControlFlowChild(node.getNamedChild(i), parent, path);
        }
    }

    private void visitControlFlowChild(TSNode node, ElementIdentifier parent, String path) {
        if (node.isNull()) {
            return;
        }
        String type = node.getType();
        switch (type) {
            case "import_statement" -> {
                visitImportStatement(node, path);
                controlFlowImportCount++;
            }
            case "import_from_statement" -> {
                visitImportFromStatement(node, path);
                controlFlowImportCount++;
            }
            case "class_definition" -> {
                visitClassDefinition(node, parent, path);
                controlFlowClassCount++;
            }
            case "function_definition" -> {
                visitFunctionDefinition(node, parent, path);
                controlFlowFunctionCount++;
            }
            case "decorated_definition" -> visitDecoratedDefinitionFromControlFlow(node, parent, path);
            case "assignment" -> {
                // Variables inside control-flow blocks stay excluded (ANTLR parity).
            }
            case "expression_statement" -> visitExpressionStatementStructureOnly(node, parent, path);
            case "if_statement", "for_statement", "while_statement", "try_statement", "with_statement", "else_clause", "elif_clause", "except_clause", "except_group_clause", "finally_clause", "block", "do_statement" -> visitControlFlowStructure(
                    node, parent, path);
            default -> visitControlFlowStructure(node, parent, path);
        }
    }

    private void visitDecoratedDefinitionFromControlFlow(TSNode node, ElementIdentifier parent, String path) {
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String childType = child.getType();
            if ("class_definition".equals(childType)) {
                visitClassDefinition(child, parent, path);
                controlFlowClassCount++;
            } else if ("function_definition".equals(childType)) {
                visitFunctionDefinition(child, parent, path);
                controlFlowFunctionCount++;
            }
        }
    }

    private void visitExpressionStatementStructureOnly(TSNode node, ElementIdentifier parent, String path) {
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String childType = child.getType();
            if ("class_definition".equals(childType)) {
                visitClassDefinition(child, parent, path);
                controlFlowClassCount++;
            } else if ("function_definition".equals(childType)) {
                visitFunctionDefinition(child, parent, path);
                controlFlowFunctionCount++;
            } else if ("decorated_definition".equals(childType)) {
                visitDecoratedDefinitionFromControlFlow(child, parent, path);
            } else if ("import_statement".equals(childType)) {
                visitImportStatement(child, path);
                controlFlowImportCount++;
            } else if ("import_from_statement".equals(childType)) {
                visitImportFromStatement(child, path);
                controlFlowImportCount++;
            }
            // skip assignment / walrus / strings
        }
    }

    private void visitExpressionStatement(TSNode node, ElementIdentifier parent, String path) {
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String childType = child.getType();
            if ("assignment".equals(childType)) {
                visitAssignment(child, parent, path);
            } else if ("class_definition".equals(childType)) {
                visitClassDefinition(child, parent, path);
            } else if ("function_definition".equals(childType)) {
                visitFunctionDefinition(child, parent, path);
            } else if ("decorated_definition".equals(childType)) {
                visitDecoratedDefinition(child, parent, path);
            } else if (!"lambda".equals(childType) && !"named_expression".equals(childType) && !"match_statement".equals(childType) && !"string".equals(
                    childType) && !"concatenated_string".equals(childType)) {
                visitNamedChildren(child, parent, path);
            }
        }
    }

    private void visitDecoratedDefinition(TSNode node, ElementIdentifier parent, String path) {
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String childType = child.getType();
            if ("class_definition".equals(childType)) {
                visitClassDefinition(child, parent, path);
            } else if ("function_definition".equals(childType)) {
                visitFunctionDefinition(child, parent, path);
            }
            // decorators themselves are not stored
        }
    }

    private void visitClassDefinition(TSNode node, ElementIdentifier parent, String path) {
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        ElementIdentifier classId = new ElementIdentifier(name, path, Type.CLASS);
        List<String> inherits = collectInherits(node);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());

        TSNode body = node.getChildByFieldName("body");
        if (body != null && !body.isNull()) {
            visitNamedChildren(body, classId, path);
        }
        addClassElement(name, path, parent, inherits, startLine, endLine);
    }

    private void visitFunctionDefinition(TSNode node, ElementIdentifier parent, String path) {
        String name = childTextByField(node, "name");
        if (name == null || name.isBlank()) {
            return;
        }
        ElementIdentifier functionId = new ElementIdentifier(name, path, Type.FUNCTION);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        boolean async = hasAsyncKeyword(node);

        TSNode body = node.getChildByFieldName("body");
        List<String> callees = new ArrayList<>();
        if (body != null && !body.isNull()) {
            // Nested defs first (ANTLR visits stmts then registers the function).
            visitNamedChildren(body, functionId, path);
            // ANTLR collectCallNamesFromTree walks the entire block, including nested def bodies.
            collectCallNamesFromTree(body, callees);
        }
        addFunctionElement(name, path, parent, startLine, endLine, callees, async);
    }

    private void visitAssignment(TSNode node, ElementIdentifier parent, String path) {
        TSNode left = node.getChildByFieldName("left");
        if (left == null || left.isNull()) {
            return;
        }
        List<String> varNames = extractAssignmentNames(left);
        if (varNames.isEmpty()) {
            return;
        }
        TSNode right = node.getChildByFieldName("right");
        TSNode typeNode = node.getChildByFieldName("type");
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());

        // B3: annotated-only class fields (id: int) — no RHS.
        if (right == null || right.isNull()) {
            if (typeNode != null && !typeNode.isNull() && parent.type() == Type.CLASS) {
                String annotation = textOf(typeNode);
                for (String name : varNames) {
                    addVariableElement(name, path, annotation, parent, startLine, endLine);
                    annotatedOnlyClassFieldCount++;
                }
            }
            return;
        }

        boolean multiTarget = varNames.size() > 1;
        boolean callRhs = "call".equals(right.getType());
        List<String> values = extractAssignmentNames(right);
        boolean mismatched = varNames.size() != values.size();

        // B2: unpacking with call RHS or length mismatch — each target as "any", never throw.
        if (multiTarget && (callRhs || mismatched)) {
            for (String name : varNames) {
                addVariableElement(name, path, "any", parent, startLine, endLine);
                unpackingAsAnyVariableCount++;
            }
            return;
        }

        // B3: annotated assignment with value (x: int = 5) — annotation wins as type.
        if (typeNode != null && !typeNode.isNull()) {
            String annotation = textOf(typeNode);
            for (String name : varNames) {
                addVariableElement(name, path, annotation, parent, startLine, endLine);
                annotatedAssignmentCount++;
            }
            return;
        }

        if (mismatched) {
            for (String name : varNames) {
                addVariableElement(name, path, "any", parent, startLine, endLine);
                unpackingAsAnyVariableCount++;
            }
            return;
        }

        List<String> types = inferTypesFromValues(values);
        for (int i = 0; i < varNames.size(); i++) {
            addVariableElement(varNames.get(i), path, types.get(i), parent, startLine, endLine);
        }
    }

    private List<String> extractAssignmentNames(TSNode node) {
        List<String> names = new ArrayList<>();
        String type = node.getType();
        if ("identifier".equals(type) || "attribute".equals(type) || "subscript".equals(type)) {
            names.add(textOf(node));
            return names;
        }
        if ("pattern_list".equals(type) || "tuple_pattern".equals(type) || "list_pattern".equals(type) || "expression_list".equals(type) || "tuple".equals(
                type) || "list".equals(type)) {
            int childCount = node.getNamedChildCount();
            for (int i = 0; i < childCount; i++) {
                names.addAll(extractAssignmentNames(node.getNamedChild(i)));
            }
            return names;
        }
        // Fallback: treat whole node as one name/value (matches ANTLR getText() for a single test).
        names.add(textOf(node));
        return names;
    }

    private List<String> inferTypesFromValues(List<String> values) {
        List<String> types = new ArrayList<>();
        for (String value : values) {
            types.add(inferTypeFromValue(value));
        }
        return types;
    }

    private static String inferTypeFromValue(String value) {
        if (value.matches("^-?\\d+$")) {
            return "int";
        }
        if (value.matches("^-?\\d+\\.\\d+$")) {
            return "float";
        }
        if (value.matches("^\".*\"$")) {
            return "str";
        }
        if ("True".equals(value) || "False".equals(value)) {
            return "bool";
        }
        return "any";
    }

    private List<String> collectInherits(TSNode classNode) {
        List<String> inherits = new ArrayList<>();
        TSNode superclasses = classNode.getChildByFieldName("superclasses");
        if (superclasses == null || superclasses.isNull()) {
            return inherits;
        }
        int childCount = superclasses.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = superclasses.getNamedChild(i);
            String text = textOf(child);
            if (!text.isBlank()) {
                inherits.add(text);
            }
        }
        return inherits;
    }

    /**
     * Replicates ANTLR {@code collectCallNamesFromTree}/{@code visitAtom_expr}: for each call,
     * take the attribute name before {@code (} if present, else the identifier being called.
     * Walks nested function bodies as ANTLR does.
     */
    private void collectCallNamesFromTree(TSNode node, List<String> names) {
        if (node.isNull()) {
            return;
        }
        if ("call".equals(node.getType())) {
            TSNode function = node.getChildByFieldName("function");
            if (function != null && !function.isNull()) {
                String callee = resolveCalleeName(function);
                if (callee != null && !callee.isBlank()) {
                    names.add(callee);
                }
            }
        }
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            collectCallNamesFromTree(node.getNamedChild(i), names);
        }
    }

    private @Nullable String resolveCalleeName(TSNode functionNode) {
        String type = functionNode.getType();
        if ("identifier".equals(type)) {
            return textOf(functionNode);
        }
        if ("attribute".equals(type)) {
            TSNode attr = functionNode.getChildByFieldName("attribute");
            if (attr != null && !attr.isNull()) {
                return textOf(attr);
            }
        }
        String text = textOf(functionNode);
        int lastDot = text.lastIndexOf('.');
        return lastDot >= 0 ? text.substring(lastDot + 1) : text;
    }

    private void visitImportStatement(TSNode node, String path) {
        List<String> importedNames = new ArrayList<>();
        int childCount = node.getNamedChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            if ("dotted_name".equals(child.getType()) || "aliased_import".equals(child.getType())) {
                TSNode nameNode = "aliased_import".equals(child.getType()) ? child.getChildByFieldName("name") : child;
                if (nameNode != null && !nameNode.isNull()) {
                    importedNames.add(textOf(nameNode));
                }
            }
        }
        addPendingImports(path, importedNames);
    }

    private void visitImportFromStatement(TSNode node, String path) {
        List<String> importedNames = new ArrayList<>();
        String base = "";
        TSNode moduleName = node.getChildByFieldName("module_name");
        if (moduleName != null && !moduleName.isNull()) {
            base = textOf(moduleName);
        }
        int childCount = node.getNamedChildCount();
        boolean sawNameList = false;
        for (int i = 0; i < childCount; i++) {
            TSNode child = node.getNamedChild(i);
            String childType = child.getType();
            if (("dotted_name".equals(childType) || "aliased_import".equals(childType) || "identifier".equals(childType)) && child != moduleName) {
                sawNameList = true;
                String name;
                if ("aliased_import".equals(childType)) {
                    TSNode nameNode = child.getChildByFieldName("name");
                    name = nameNode != null && !nameNode.isNull() ? textOf(nameNode) : textOf(child);
                } else {
                    name = textOf(child);
                }
                if (!name.isBlank() && !name.equals(base)) {
                    importedNames.add(base.isEmpty() ? name : base + "." + name);
                }
            } else if ("wildcard_import".equals(childType)) {
                sawNameList = true;
                if (!base.isEmpty()) {
                    importedNames.add(base);
                }
            }
        }
        if (!sawNameList && !base.isEmpty()) {
            importedNames.add(base);
        }
        addPendingImports(path, importedNames);
    }

    private void addPendingImports(String path, List<String> importedNames) {
        if (importedNames.isEmpty()) {
            return;
        }
        List<String> pending = pendingImportsByPath.get(path);
        if (pending == null) {
            pending = new ArrayList<>();
            pendingImportsByPath.put(path, pending);
        }
        pending.addAll(importedNames);
    }

    private void visitComment(TSNode node, String path, List<Comment> fileComments) {
        String raw = textOf(node).trim();
        if (!isValidComment(raw)) {
            return;
        }
        String cleansed = cleanseComment(raw);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        fileComments.add(new Comment(cleansed, startLine, endLine, path));
    }

    private void visitPossibleDocstring(TSNode node, String path, List<Comment> fileComments) {
        String raw = textOf(node).trim();
        if (!isValidComment(raw)) {
            return;
        }
        String cleansed = cleanseComment(raw);
        int startLine = lineOf(node.getStartPoint().getRow());
        int endLine = lineOf(node.getEndPoint().getRow());
        fileComments.add(new Comment(cleansed, startLine, endLine, path));
    }

    private static boolean isValidComment(String text) {
        return !text.isEmpty() && (text.startsWith("#") || text.startsWith("\"\"\"") || text.startsWith("'''"));
    }

    /** Same cleansing as {@code Python3CommentExtractor#cleanseComment}. */
    private static String cleanseComment(String comment) {
        String cleansed = comment.replaceAll("^# ?", "").trim();
        cleansed = cleansed.replaceAll("^['\"]{3}|['\"]{3}$", "").trim();
        cleansed = cleansed.replaceAll("\\n+", " ").replaceAll("\\s{2,}", " ").trim();
        return cleansed;
    }

    private static boolean hasAsyncKeyword(TSNode functionNode) {
        int childCount = functionNode.getChildCount();
        for (int i = 0; i < childCount; i++) {
            TSNode child = functionNode.getChild(i);
            if ("async".equals(child.getType())) {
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
            if (match.getCaptures() != null && match.getCaptures().length > 0) {
                TSNode node = match.getCaptures()[0].getNode();
                int line = lineOf(node.getStartPoint().getRow());
                errorOccurrences.add(new ErrorOccurrence(relativePath, line, sourceLineAt(line)));
            }
        }
    }

    private String sourceLineAt(int oneBasedLine) {
        int index = oneBasedLine - 1;
        if (index < 0 || index >= currentSourceLines.length) {
            return "";
        }
        return currentSourceLines[index].trim();
    }

    private void addVariableElement(String varName, String path, String dataType, ElementIdentifier parent, int startLine, int endLine) {
        VariableElement variable = new VariableElement(varName, path, dataType, parent, startLine, endLine);
        elementRegistry.addVariable(variable);
        extractedVariables.add(new ExtractedSymbol(varName, path, startLine, parent.name()));
    }

    private void addFunctionElement(String name, String path, ElementIdentifier parent, int startLine, int endLine, List<String> calleeNames, boolean async) {
        Element function = new Element(name, path, Type.FUNCTION, parent, startLine, endLine);
        for (String callee : calleeNames) {
            function.addCalleeName(callee);
        }
        elementRegistry.addFunction(function);
        ExtractedSymbol symbol = new ExtractedSymbol(name, path, startLine, parent.name());
        extractedFunctions.add(symbol);
        if (async) {
            extractedAsyncFunctions.add(symbol);
        }
    }

    private void addClassElement(String name, String path, ElementIdentifier parent, List<String> inherits, int startLine, int endLine) {
        ClassElement classElement = new ClassElement(name, path, parent, startLine, endLine, inherits);
        elementRegistry.addClass(classElement);
        extractedClasses.add(new ExtractedSymbol(name, path, startLine, parent.name()));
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

    @Override
    protected CommonTokenStream buildTokens(Path absoluteFile, Path relativeFile) {
        throw new UnsupportedOperationException("Tree-sitter Python extractor does not build ANTLR tokens");
    }

    @Override
    public void extractElements(CommonTokenStream tokens) {
        throw new UnsupportedOperationException("Tree-sitter Python extractor does not parse ANTLR tokens");
    }
}
