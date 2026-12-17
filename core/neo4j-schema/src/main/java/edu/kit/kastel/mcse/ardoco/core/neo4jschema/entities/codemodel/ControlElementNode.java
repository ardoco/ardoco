/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code ControlElement} for a control element (for example a method) of a code model.
 */
@Node("ControlElement")
public class ControlElementNode extends CodeItemNode {
    public ControlElementNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected ControlElementNode() {
    }
}
