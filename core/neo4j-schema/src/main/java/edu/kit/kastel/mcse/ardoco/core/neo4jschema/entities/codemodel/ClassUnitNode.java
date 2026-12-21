/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code ClassUnit} for a class of a code model.
 */
@Node("ClassUnit")
public class ClassUnitNode extends DatatypeNode {
    public ClassUnitNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected ClassUnitNode() {
    }
}
