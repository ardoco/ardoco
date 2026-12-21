/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code CodeAssembly} for an assembly of a code model, with its optional programming language and the names of the modules it
 * imports; a missing list of module names stays missing.
 */
@Node("CodeAssembly")
public class CodeAssemblyNode extends CodeModuleNode {
    private @Nullable String language;
    private @Nullable List<String> importedModuleNames;

    public CodeAssemblyNode(String name, String ardocoId, @Nullable String language) {
        super(name, ardocoId);
        this.language = language;
    }

    protected CodeAssemblyNode() {
    }

    public @Nullable String getLanguage() {
        return language;
    }

    public @Nullable List<String> getImportedModuleNames() {
        return importedModuleNames;
    }

    public void setImportedModuleNames(@Nullable List<String> importedModuleNames) {
        this.importedModuleNames = importedModuleNames;
    }
}
