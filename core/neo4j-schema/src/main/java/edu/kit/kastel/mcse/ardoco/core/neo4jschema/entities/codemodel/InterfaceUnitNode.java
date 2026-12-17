/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import org.springframework.data.neo4j.core.schema.Node;

@Node("InterfaceUnit")
public class InterfaceUnitNode extends DatatypeNode {
    public InterfaceUnitNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected InterfaceUnitNode() {
    }
}
