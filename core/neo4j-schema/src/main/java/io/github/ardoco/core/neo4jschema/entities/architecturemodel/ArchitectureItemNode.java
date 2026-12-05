/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.entities.architecturemodel;

import org.springframework.data.neo4j.core.schema.Node;

import io.github.ardoco.core.neo4jschema.entities.inconsistencies.ArchitectureType;
import io.github.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

@Node("ArchitectureItem")
public abstract class ArchitectureItemNode extends TraceableNode {

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    protected String name;

    protected ArchitectureItemNode(String name, String ardocoId) {
        super(ardocoId);
        this.name = name;
    }

    protected ArchitectureItemNode() {
    }

    public String getName() {
        return name;
    }

    @Override
    public String getArdocoId() {
        return ardocoId;
    }

    @Override
    public ArchitectureType getModelType() {
        return ArchitectureType.ARCHITECTURE;
    }
}
