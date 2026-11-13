/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.tree.ParseTree;

import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptLexer;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.ArgumentsExpressionContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.ArrowFunctionDeclarationContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.ClassDeclarationContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.EnumDeclarationContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.FunctionDeclarationContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.FunctionExpressionContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.ImportStatementContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.InterfaceDeclarationContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.MemberDotExpressionContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.MethodDeclarationExpressionContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.MethodSignatureContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.ProgramContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.antlr4.typescript.TypeScriptParser.VariableDeclarationContext;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ClassElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.PackageElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.PathExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

/**
 * Responsible for extracting structural elements from TypeScript files. The
 * extracted elements are stored in a TypeScriptElementStorageRegistry.
 */
@SuppressWarnings("java:S100")
public class TypeScriptElementExtractor extends ElementExtractor {
    private final TypeScriptElementStorageRegistry elementRegistry;
    private final LinkedHashMap<String, List<String>> pendingImportsByPath = new LinkedHashMap<>();
    private final CountingErrorListener errorListener = new CountingErrorListener();
    private final List<FileParseTiming> fileParseTimings = new ArrayList<>();
    private int filesWithParseErrors;

    public TypeScriptElementExtractor() {
        super();
        this.elementRegistry = new TypeScriptElementStorageRegistry();
        this.commentExtractor = new TypeScriptCommentExtractor(elementRegistry);
    }

    public TypeScriptElementExtractor(TypeScriptElementStorageRegistry elementRegistry) {
        super();
        this.elementRegistry = elementRegistry;
        this.commentExtractor = new TypeScriptCommentExtractor(elementRegistry);
    }

    public int getParseErrorCount() {
        return errorListener.getErrorCount();
    }

    public int getFilesWithParseErrors() {
        return filesWithParseErrors;
    }

    public List<String> getParseErrorMessages() {
        return List.copyOf(errorListener.getMessages());
    }

    /**
     * Per-file parse timings from the last {@link #extract(String)} call, slowest first.
     */
    public List<FileParseTiming> getFileParseTimings() {
        return fileParseTimings.stream().sorted(Comparator.comparingLong(FileParseTiming::elapsedMs).reversed()).toList();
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
            // Same extensions as other languages, plus skip declaration/test noise for TLR structure.
            typeScriptFiles.addAll(files.filter(Files::isRegularFile)
                    .filter(f -> f.toString().endsWith(".ts"))
                    .filter(f -> !f.toString().endsWith(".d.ts"))
                    .filter(f -> !f.getFileName().toString().endsWith(".test.ts"))
                    .filter(f -> !f.getFileName().toString().endsWith(".spec.ts"))
                    .toList());
        } catch (IOException e) {
            logger.error("I/O operation failed", e);
        }
        return typeScriptFiles;
    }

    @Override
    public void extract(String directoryPath) {
        Path root = Path.of(directoryPath).toAbsolutePath().normalize();
        List<Path> files = getFiles(directoryPath);
        fileParseTimings.clear();
        int index = 0;
        for (Path file : files) {
            index++;
            Path absolute = file.toAbsolutePath().normalize();
            Path relative = root.relativize(absolute);
            if (index == 1 || index % 10 == 0 || index == files.size()) {
                logger.info("TypeScript extract {}/{}: {}", index, files.size(), relative);
            }
            long started = System.nanoTime();
            extractContent(absolute, relative);
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            fileParseTimings.add(new FileParseTiming(relative.toString().replace('\\', '/'), elapsedMs));
        }
    }

    @Override
    protected CommonTokenStream buildTokens(Path absoluteFile, Path relativeFile) throws IOException {
        CharStream charStream = CharStreams.fromReader(Files.newBufferedReader(absoluteFile), relativeFile.toString());
        TypeScriptLexer lexer = new TypeScriptLexer(charStream);
        return new CommonTokenStream(lexer);
    }

    @Override
    public void extractElements(CommonTokenStream tokens) {
        int errorsBefore = errorListener.getErrorCount();
        ProgramContext ctx = buildContext(tokens);
        if (errorListener.getErrorCount() > errorsBefore) {
            filesWithParseErrors++;
        }
        ElementIdentifier moduleIdentifier = new ElementIdentifier(PathExtractor.extractNameFromPath(ctx), PathExtractor.extractPath(ctx), Type.MODULE);
        visitProgram(ctx, moduleIdentifier);
        addModule(ctx);
    }

    /**
     * Same parse style as {@code Python3ElementExtractor}/{@code JavaElementExtractor}:
     * default ANTLR prediction and error recovery, plus a counting error listener for metrics.
     */
    private ProgramContext buildContext(CommonTokenStream tokenStream) {
        TypeScriptParser parser = new TypeScriptParser(tokenStream);
        parser.removeErrorListeners();
        parser.addErrorListener(errorListener);
        return parser.program();
    }

    public record FileParseTiming(String relativePath, long elapsedMs) {
    }

    private void visitProgram(ProgramContext ctx, ElementIdentifier moduleIdentifier) {
        if (ctx.sourceElements() == null) {
            return;
        }
        for (TypeScriptParser.SourceElementContext sourceElement : ctx.sourceElements().sourceElement()) {
            visitSourceElement(sourceElement, moduleIdentifier);
        }
    }

    private void visitSourceElement(TypeScriptParser.SourceElementContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.statement() != null) {
            visitStatement(ctx.statement(), parentIdentifier);
        }
    }

    private void visitStatement(TypeScriptParser.StatementContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.importStatement() != null) {
            visitImportStatement(ctx.importStatement());
        } else if (ctx.classDeclaration() != null) {
            visitClassDeclaration(ctx.classDeclaration(), parentIdentifier);
        } else if (ctx.interfaceDeclaration() != null) {
            visitInterfaceDeclaration(ctx.interfaceDeclaration(), parentIdentifier);
        } else if (ctx.functionDeclaration() != null) {
            visitFunctionDeclaration(ctx.functionDeclaration(), parentIdentifier);
        } else if (ctx.enumDeclaration() != null) {
            visitEnumDeclaration(ctx.enumDeclaration(), parentIdentifier);
        } else if (ctx.variableStatement() != null) {
            visitVariableStatement(ctx.variableStatement(), parentIdentifier);
        } else if (ctx.exportStatement() != null) {
            visitExportStatement(ctx.exportStatement(), parentIdentifier);
        } else if (ctx.arrowFunctionDeclaration() != null) {
            // Top-level anonymous arrows are ignored; only named assignments are extracted.
        } else if (ctx.block() != null && ctx.block().statementList() != null) {
            for (TypeScriptParser.StatementContext nested : ctx.block().statementList().statement()) {
                visitStatement(nested, parentIdentifier);
            }
        } else if (ctx.statement() != null) {
            // Handles "Export statement"
            visitStatement(ctx.statement(), parentIdentifier);
        }
    }

    private void visitExportStatement(TypeScriptParser.ExportStatementContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx instanceof TypeScriptParser.ExportDeclarationContext exportDeclaration && exportDeclaration.declaration() != null) {
            TypeScriptParser.DeclarationContext declaration = exportDeclaration.declaration();
            if (declaration.classDeclaration() != null) {
                visitClassDeclaration(declaration.classDeclaration(), parentIdentifier);
            } else if (declaration.interfaceDeclaration() != null) {
                visitInterfaceDeclaration(declaration.interfaceDeclaration(), parentIdentifier);
            } else if (declaration.functionDeclaration() != null) {
                visitFunctionDeclaration(declaration.functionDeclaration(), parentIdentifier);
            } else if (declaration.variableStatement() != null) {
                visitVariableStatement(declaration.variableStatement(), parentIdentifier);
            } else if (declaration.enumDeclaration() != null) {
                visitEnumDeclaration(declaration.enumDeclaration(), parentIdentifier);
            }
        }
    }

    private void visitImportStatement(ImportStatementContext ctx) {
        List<String> importedNames = new ArrayList<>();
        if (ctx.importFromBlock() != null && ctx.importFromBlock().importFrom() != null && ctx.importFromBlock().importFrom().StringLiteral() != null) {
            String modulePath = stripQuotes(ctx.importFromBlock().importFrom().StringLiteral().getText());
            if (ctx.importFromBlock().importModuleItems() != null) {
                for (TypeScriptParser.ImportAliasNameContext alias : ctx.importFromBlock().importModuleItems().importAliasName()) {
                    String exportName = alias.moduleExportName().getText();
                    importedNames.add(modulePath + "." + stripQuotes(exportName));
                }
            } else if (ctx.importFromBlock().importNamespace() != null) {
                importedNames.add(modulePath);
            } else if (ctx.importFromBlock().importDefault() != null) {
                importedNames.add(modulePath);
            } else {
                importedNames.add(modulePath);
            }
        } else if (ctx.importFromBlock() != null && ctx.importFromBlock().StringLiteral() != null) {
            importedNames.add(stripQuotes(ctx.importFromBlock().StringLiteral().getText()));
        }

        String importPath = PathExtractor.extractPath(ctx);
        pendingImportsByPath.computeIfAbsent(importPath, key -> new ArrayList<>()).addAll(importedNames);
    }

    private ElementIdentifier visitClassDeclaration(ClassDeclarationContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.identifier() == null) {
            return null;
        }
        String name = ctx.identifier().getText();
        String path = PathExtractor.extractPath(ctx);
        List<String> inherits = getParentClasses(ctx);
        ElementIdentifier identifier = new ElementIdentifier(name, path, Type.CLASS);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();

        if (ctx.classTail() != null && ctx.classTail().classElement() != null) {
            for (TypeScriptParser.ClassElementContext classElement : ctx.classTail().classElement()) {
                visitClassElement(classElement, identifier);
            }
        }

        addClassElement(name, path, parentIdentifier, inherits, startLine, endLine);
        return identifier;
    }

    private void visitClassElement(TypeScriptParser.ClassElementContext ctx, ElementIdentifier classIdentifier) {
        if (ctx.constructorDeclaration() != null) {
            visitConstructorDeclaration(ctx.constructorDeclaration(), classIdentifier);
        } else if (ctx.propertyMemberDeclaration() instanceof MethodDeclarationExpressionContext method) {
            visitMethodDeclaration(method, classIdentifier);
        } else if (ctx.statement() != null) {
            visitStatement(ctx.statement(), classIdentifier);
        }
    }

    private void visitConstructorDeclaration(TypeScriptParser.ConstructorDeclarationContext ctx, ElementIdentifier parentIdentifier) {
        String name = "constructor";
        String path = PathExtractor.extractPath(ctx);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();
        List<String> calleeNames = new ArrayList<>();
        if (ctx.functionBody() != null) {
            collectCallNamesFromTree(ctx.functionBody(), calleeNames);
            visitFunctionBody(ctx.functionBody(), parentIdentifier);
        }
        addFunctionElement(name, path, parentIdentifier, startLine, endLine, calleeNames);
    }

    private void visitMethodDeclaration(MethodDeclarationExpressionContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.propertyName() == null) {
            return;
        }
        String name = ctx.propertyName().getText();
        String path = PathExtractor.extractPath(ctx);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();
        List<String> calleeNames = new ArrayList<>();
        if (ctx.functionBody() != null) {
            collectCallNamesFromTree(ctx.functionBody(), calleeNames);
            visitFunctionBody(ctx.functionBody(), parentIdentifier);
        }
        addFunctionElement(name, path, parentIdentifier, startLine, endLine, calleeNames);
    }

    private ElementIdentifier visitInterfaceDeclaration(InterfaceDeclarationContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.identifier() == null) {
            return null;
        }
        String name = ctx.identifier().getText();
        String path = PathExtractor.extractPath(ctx);
        ElementIdentifier identifier = new ElementIdentifier(name, path, Type.INTERFACE);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();

        if (ctx.objectType() != null && ctx.objectType().typeBody() != null) {
            for (TypeScriptParser.TypeMemberContext typeMember : ctx.objectType().typeBody().typeMember()) {
                if (typeMember.methodSignature() != null) {
                    visitMethodSignature(typeMember.methodSignature(), identifier);
                }
            }
        }

        addInterfaceElement(name, path, parentIdentifier, startLine, endLine);
        return identifier;
    }

    private void visitMethodSignature(MethodSignatureContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.propertyName() == null) {
            return;
        }
        String name = ctx.propertyName().getText();
        String path = PathExtractor.extractPath(ctx);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();
        addFunctionElement(name, path, parentIdentifier, startLine, endLine, List.of());
    }

    private ElementIdentifier visitFunctionDeclaration(FunctionDeclarationContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.identifier() == null) {
            return null;
        }
        String name = ctx.identifier().getText();
        String path = PathExtractor.extractPath(ctx);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();
        List<String> calleeNames = new ArrayList<>();
        if (ctx.functionBody() != null) {
            collectCallNamesFromTree(ctx.functionBody(), calleeNames);
            visitFunctionBody(ctx.functionBody(), parentIdentifier);
        }
        addFunctionElement(name, path, parentIdentifier, startLine, endLine, calleeNames);
        return new ElementIdentifier(name, path, Type.FUNCTION);
    }

    private void visitEnumDeclaration(EnumDeclarationContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.identifier() == null) {
            return;
        }
        String name = ctx.identifier().getText();
        String path = PathExtractor.extractPath(ctx);
        int startLine = ctx.getStart().getLine();
        int endLine = ctx.getStop().getLine();
        addClassElement(name, path, parentIdentifier, List.of(), startLine, endLine);
    }

    private void visitVariableStatement(TypeScriptParser.VariableStatementContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.variableDeclarationList() == null) {
            return;
        }
        for (VariableDeclarationContext declaration : ctx.variableDeclarationList().variableDeclaration()) {
            visitVariableDeclaration(declaration, parentIdentifier);
        }
    }

    private void visitVariableDeclaration(VariableDeclarationContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx.identifierOrKeyWord() == null || ctx.singleExpression().isEmpty()) {
            return;
        }
        String name = ctx.identifierOrKeyWord().getText();
        for (TypeScriptParser.SingleExpressionContext expression : ctx.singleExpression()) {
            ArrowFunctionDeclarationContext arrow = findArrowFunction(expression);
            if (arrow != null) {
                String path = PathExtractor.extractPath(ctx);
                int startLine = ctx.getStart().getLine();
                int endLine = ctx.getStop().getLine();
                List<String> calleeNames = new ArrayList<>();
                if (arrow.arrowFunctionBody() != null) {
                    collectCallNamesFromTree(arrow.arrowFunctionBody(), calleeNames);
                    if (arrow.arrowFunctionBody().functionBody() != null) {
                        visitFunctionBody(arrow.arrowFunctionBody().functionBody(), parentIdentifier);
                    }
                }
                addFunctionElement(name, path, parentIdentifier, startLine, endLine, calleeNames);
                return;
            }
        }
    }

    private ArrowFunctionDeclarationContext findArrowFunction(TypeScriptParser.SingleExpressionContext expression) {
        if (expression instanceof FunctionExpressionContext functionExpression && functionExpression.anonymousFunction() != null) {
            return functionExpression.anonymousFunction().arrowFunctionDeclaration();
        }
        return null;
    }

    private void visitFunctionBody(TypeScriptParser.FunctionBodyContext ctx, ElementIdentifier parentIdentifier) {
        if (ctx == null || ctx.sourceElements() == null) {
            return;
        }
        for (TypeScriptParser.SourceElementContext sourceElement : ctx.sourceElements().sourceElement()) {
            visitSourceElement(sourceElement, parentIdentifier);
        }
    }

    private List<String> getParentClasses(ClassDeclarationContext ctx) {
        List<String> parentClasses = new ArrayList<>();
        if (ctx.classHeritage() != null && ctx.classHeritage().classExtendsClause() != null && ctx.classHeritage()
                .classExtendsClause()
                .typeReference() != null) {
            parentClasses.add(ctx.classHeritage().classExtendsClause().typeReference().getText());
        }
        if (ctx.classHeritage() != null && ctx.classHeritage().implementsClause() != null && ctx.classHeritage()
                .implementsClause()
                .classOrInterfaceTypeList() != null) {
            for (TypeScriptParser.TypeReferenceContext typeReference : ctx.classHeritage().implementsClause().classOrInterfaceTypeList().typeReference()) {
                parentClasses.add(typeReference.getText());
            }
        }
        return parentClasses;
    }

    private void collectCallNamesFromTree(ParseTree tree, List<String> names) {
        if (tree instanceof ArgumentsExpressionContext argumentsExpression) {
            collectCallName(argumentsExpression, names);
        }
        for (int i = 0; i < tree.getChildCount(); i++) {
            collectCallNamesFromTree(tree.getChild(i), names);
        }
    }

    private void collectCallName(ArgumentsExpressionContext argumentsExpression, List<String> names) {
        TypeScriptParser.SingleExpressionContext callee = argumentsExpression.singleExpression();
        if (callee instanceof MemberDotExpressionContext memberDot && memberDot.identifierName() != null) {
            names.add(memberDot.identifierName().getText());
        } else if (callee != null) {
            String text = callee.getText();
            int lastDot = text.lastIndexOf('.');
            names.add(lastDot >= 0 ? text.substring(lastDot + 1) : text);
        }
    }

    private void addFunctionElement(String name, String path, ElementIdentifier parentIdentifier, int startLine, int endLine, List<String> calleeNames) {
        Element function = new Element(name, path, Type.FUNCTION, parentIdentifier, startLine, endLine);
        for (String callee : calleeNames) {
            function.addCalleeName(callee);
        }
        elementRegistry.addFunction(function);
    }

    private void addClassElement(String name, String path, ElementIdentifier parentIdentifier, List<String> inherits, int startLine, int endLine) {
        ClassElement classElement = new ClassElement(name, path, parentIdentifier, startLine, endLine, inherits);
        elementRegistry.addClass(classElement);
    }

    private void addInterfaceElement(String name, String path, ElementIdentifier parentIdentifier, int startLine, int endLine) {
        Element interfaceElement = new Element(name, path, Type.INTERFACE, parentIdentifier, startLine, endLine);
        elementRegistry.addInterface(interfaceElement);
    }

    private void addModule(ParserRuleContext ctx) {
        String name = PathExtractor.extractNameFromPath(ctx);
        String path = PathExtractor.extractPath(ctx);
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

    private String resolveParentPath(String packagePath) {
        if (packagePath.isEmpty()) {
            return "";
        }
        String withoutTrailingSlash = packagePath.substring(0, packagePath.length() - 1);
        int lastSlash = withoutTrailingSlash.lastIndexOf('/');
        return lastSlash < 0 ? "" : withoutTrailingSlash.substring(0, lastSlash + 1);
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

    private static final class CountingErrorListener extends BaseErrorListener {
        private static final int MAX_STORED_MESSAGES = 400;
        private int errorCount;
        private final List<String> messages = new ArrayList<>();

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
            errorCount++;
            if (messages.size() < MAX_STORED_MESSAGES) {
                messages.add(line + ":" + charPositionInLine + " " + msg);
            }
        }

        private int getErrorCount() {
            return errorCount;
        }

        private List<String> getMessages() {
            return messages;
        }
    }

}
