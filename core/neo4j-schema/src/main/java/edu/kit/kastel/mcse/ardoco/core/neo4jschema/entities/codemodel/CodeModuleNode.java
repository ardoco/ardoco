/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code CodeModule} for a module of a code model.
 */
@Node("CodeModule")
public class CodeModuleNode extends CodeItemNode {
    public CodeModuleNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected CodeModuleNode() {
    }
}
