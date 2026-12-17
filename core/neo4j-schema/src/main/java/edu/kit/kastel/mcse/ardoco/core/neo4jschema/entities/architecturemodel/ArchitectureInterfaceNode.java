/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel;

import java.util.SortedSet;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/**
 * Graph node with the label {@code ArchitectureInterface} for an interface of an architecture model. It keeps the optional interface type and links to its
 * method signatures with {@code HAS_METHOD}.
 */
@Node("ArchitectureInterface")
public class ArchitectureInterfaceNode extends ArchitectureItemNode {

    private @Nullable String type;

    @Relationship(type = "HAS_METHOD", direction = Relationship.Direction.OUTGOING)
    private SortedSet<ArchitectureMethodNode> methodSignatures = new TreeSet<>();

    public ArchitectureInterfaceNode(String name, @Nullable String type, String ardocoId) {
        super(name, ardocoId);
        this.type = type;
    }

    protected ArchitectureInterfaceNode() {
    }

    public void addMethodSignature(ArchitectureMethodNode methodNode) {
        this.methodSignatures.add(methodNode);
    }

    public @Nullable String getType() {
        return type;
    }

    public SortedSet<ArchitectureMethodNode> getMethodSignatures() {
        return methodSignatures;
    }
}
