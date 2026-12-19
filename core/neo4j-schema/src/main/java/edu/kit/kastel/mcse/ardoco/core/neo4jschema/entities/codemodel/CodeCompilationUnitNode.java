/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code CodeCompilationUnit} for a compilation unit (a source file) of a code model. It keeps the file extension, the
 * programming language, the path elements and the names of the imported modules; a missing list of module names stays missing.
 */
@Node("CodeCompilationUnit")
public class CodeCompilationUnitNode extends CodeItemNode {

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String extension; // File extension
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String language; // Enum stored as String
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private List<String> pathElements;
    private @Nullable List<String> importedModuleNames;

    public CodeCompilationUnitNode(String name, String ardocoId, String extension, String language, List<String> pathElements) {
        super(name, ardocoId);
        this.extension = extension;
        this.language = language;
        this.pathElements = pathElements;
    }

    protected CodeCompilationUnitNode() {
    }

    public String getExtension() {
        return extension;
    }

    public String getLanguage() {
        return language;
    }

    public List<String> getPathElements() {
        return pathElements;
    }

    public @Nullable List<String> getImportedModuleNames() {
        return importedModuleNames;
    }

    public void setImportedModuleNames(@Nullable List<String> importedModuleNames) {
        this.importedModuleNames = importedModuleNames;
    }
}
