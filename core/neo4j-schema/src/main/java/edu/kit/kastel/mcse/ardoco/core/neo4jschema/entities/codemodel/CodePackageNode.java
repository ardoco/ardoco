/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code CodePackage} for a package of a code model.
 */
@Node("CodePackage")
public class CodePackageNode extends CodeItemNode {
    public CodePackageNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected CodePackageNode() {
    }
}
