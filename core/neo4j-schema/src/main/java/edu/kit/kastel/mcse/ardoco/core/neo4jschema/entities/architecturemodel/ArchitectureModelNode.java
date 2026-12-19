/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

/**
 * Graph node with the label {@code ArchitectureModel} for one architecture model. It keeps the model id and the metamodel and links to the model's components
 * ({@code HAS_COMPONENT}) and interfaces ({@code HAS_INTERFACE}).
 */
@Node("ArchitectureModel")
public class ArchitectureModelNode {

    @Id
    @GeneratedValue(generatorClass = UUIDStringGenerator.class)
    private @Nullable String id;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String modelId;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String metamodel;

    /**
     * The ids of the model's content in the order of the model, components and interfaces mixed. The {@code HAS_COMPONENT} and {@code HAS_INTERFACE}
     * relationships have no order. {@code null} for a model stored before the list was kept.
     */
    private @Nullable List<String> contentIds;

    @Relationship(type = "HAS_COMPONENT", direction = Relationship.Direction.OUTGOING)
    private List<ArchitectureComponentNode> components = new ArrayList<>();

    @Relationship(type = "HAS_INTERFACE", direction = Relationship.Direction.OUTGOING)
    private List<ArchitectureInterfaceNode> interfaces = new ArrayList<>();

    public ArchitectureModelNode(String modelId, String metamodel) {
        this.metamodel = metamodel;
        this.modelId = modelId;
    }

    protected ArchitectureModelNode() {
    }

    public void addComponent(ArchitectureComponentNode component) {
        this.components.add(component);
    }

    public void addInterface(ArchitectureInterfaceNode iface) {
        this.interfaces.add(iface);
    }

    public String getModelId() {
        return modelId;
    }

    public List<ArchitectureComponentNode> getComponents() {
        return components;
    }

    public List<ArchitectureInterfaceNode> getInterfaces() {
        return interfaces;
    }

    public String getMetamodel() {
        return metamodel;
    }

    public @Nullable List<String> getContentIds() {
        return contentIds;
    }

    public void setContentIds(@Nullable List<String> contentIds) {
        this.contentIds = contentIds;
    }

}
