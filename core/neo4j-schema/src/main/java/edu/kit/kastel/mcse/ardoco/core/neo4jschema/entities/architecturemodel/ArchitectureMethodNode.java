/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel;

import org.springframework.data.neo4j.core.schema.Node;

@Node("ArchitectureMethod")
public class ArchitectureMethodNode extends ArchitectureItemNode {

    protected ArchitectureMethodNode() {
    }

    public ArchitectureMethodNode(String name, String ardocoId) {
        super(name, ardocoId);
    }
}
