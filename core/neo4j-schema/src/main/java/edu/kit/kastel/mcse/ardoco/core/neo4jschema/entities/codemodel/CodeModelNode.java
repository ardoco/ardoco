/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.data.neo4j.core.support.UUIDStringGenerator;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;

/**
 * Graph node with the label {@code CodeModel} for one code model. It keeps the model id and the metamodel and links to the root items of the model
 * ({@code CONTAINS_CODE_ROOT}) and to every item of the code repository ({@code HAS_REPOSITORY_ITEM}).
 */
@Deterministic
@Node("CodeModel")
public class CodeModelNode {

    @Id
    @GeneratedValue(generatorClass = UUIDStringGenerator.class)
    private @Nullable String id;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String modelId;
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String metamodel; //(e.g., "CODE_WITH_COMPILATION_UNITS")

    /**
     * The model's content list as the model keeps it: its order and also items whose parent is in the list too. The {@code CONTAINS_CODE_ROOT}
     * relationships hold only the roots and no order. {@code null} for a model stored before the list was kept.
     */
    private @Nullable List<String> contentIds;

    @Relationship(type = "CONTAINS_CODE_ROOT", direction = Relationship.Direction.OUTGOING)
    private List<CodeItemNode> content = new ArrayList<>();

    @Relationship(type = "HAS_REPOSITORY_ITEM", direction = Relationship.Direction.OUTGOING)
    private Set<CodeItemNode> allRepositoryItems = new LinkedHashSet<>();

    public CodeModelNode(String modelId, String metamodel) {
        this.modelId = modelId;
        this.metamodel = metamodel;
    }

    protected CodeModelNode() {
    }

    public void addContent(CodeItemNode item) {
        this.content.add(item);
    }

    public void addRepositoryItem(CodeItemNode item) {
        this.allRepositoryItems.add(item);
    }

    public Set<CodeItemNode> getAllRepositoryItems() {
        return allRepositoryItems;
    }

    public String getModelId() {
        return modelId;
    }

    public String getMetamodel() {
        return metamodel;
    }

    public List<CodeItemNode> getContent() {
        return content;
    }

    public @Nullable List<String> getContentIds() {
        return contentIds;
    }

    public void setContentIds(@Nullable List<String> contentIds) {
        this.contentIds = contentIds;
    }
}
