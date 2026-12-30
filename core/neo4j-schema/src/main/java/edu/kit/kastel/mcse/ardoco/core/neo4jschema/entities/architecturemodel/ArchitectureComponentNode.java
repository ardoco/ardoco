/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel;

import java.util.SortedSet;
import java.util.TreeSet;

import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/**
 * Graph node with the label {@code ArchitectureComponent} for a component of an architecture model. It keeps the component type and links to its
 * subcomponents ({@code HAS_SUBCOMPONENT}) and to its provided and required interfaces ({@code PROVIDES_INTERFACE}, {@code REQUIRES_INTERFACE}).
 */
@Node("ArchitectureComponent")
public class ArchitectureComponentNode extends ArchitectureItemNode {

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String type;

    @Relationship(type = "HAS_SUBCOMPONENT", direction = Relationship.Direction.OUTGOING)
    private SortedSet<ArchitectureComponentNode> subcomponents = new TreeSet<>();

    @Relationship(type = "PROVIDES_INTERFACE", direction = Relationship.Direction.OUTGOING)
    private SortedSet<ArchitectureInterfaceNode> providedInterfaces = new TreeSet<>();

    @Relationship(type = "REQUIRES_INTERFACE", direction = Relationship.Direction.OUTGOING)
    private SortedSet<ArchitectureInterfaceNode> requiredInterfaces = new TreeSet<>();

    public ArchitectureComponentNode(String name, String type, String ardocoId) {
        super(name, ardocoId);
        this.type = type;
    }

    public ArchitectureComponentNode() {
    }

    public void addSubcomponent(ArchitectureComponentNode component) {
        this.subcomponents.add(component);
    }

    public void addProvidedInterface(ArchitectureInterfaceNode iface) {
        this.providedInterfaces.add(iface);
    }

    public void addRequiredInterface(ArchitectureInterfaceNode iface) {
        this.requiredInterfaces.add(iface);
    }

    public String getType() {
        return type;
    }

    public SortedSet<ArchitectureComponentNode> getSubcomponents() {
        return subcomponents;
    }

    public SortedSet<ArchitectureInterfaceNode> getProvidedInterfaces() {
        return providedInterfaces;
    }

    public SortedSet<ArchitectureInterfaceNode> getRequiredInterfaces() {
        return requiredInterfaces;
    }
}
