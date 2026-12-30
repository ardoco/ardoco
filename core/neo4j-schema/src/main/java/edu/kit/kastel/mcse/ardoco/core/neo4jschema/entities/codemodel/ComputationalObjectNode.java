/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code ComputationalObject} for a computational object of a code model that is not a control element. The extractors of
 * ArDoCo create only control elements, but a code model file can contain plain computational objects, and a save must not fail on them.
 */
@Node("ComputationalObject")
public class ComputationalObjectNode extends CodeItemNode {
    public ComputationalObjectNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected ComputationalObjectNode() {
    }
}
