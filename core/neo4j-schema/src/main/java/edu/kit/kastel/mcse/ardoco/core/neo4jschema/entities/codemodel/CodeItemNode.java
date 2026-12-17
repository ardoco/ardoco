/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies.ArchitectureType;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;

/**
 * Graph node with the label {@code CodeItem} for an item of a code model and base class of the more specific code item nodes. It keeps the name, the
 * comment, the parent module id and the ordered content ids, and links to its content with {@code CONTAINS_CODE_ITEM}; as a traceable node it can be the
 * end of a trace link and carry inconsistencies.
 */
@Node("CodeItem")
public class CodeItemNode extends TraceableNode implements Comparable<CodeItemNode> {

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String name;

    private @Nullable String comment;

    /**
     * The id of the parent {@code CodeModule}, if any. Stored explicitly (rather than derived from the containment hierarchy) because the domain model
     * represents
     * parent links and content lists independently: an item can appear in another item's content list while its own parent id is {@code null}. Deriving the
     * parent
     * from containment would fabricate parent links that were not present in the original model and break round-trip equality.
     */
    private @Nullable String parentModuleId;

    /**
     * The ordered ids of this item's content, stored verbatim as a node property.
     *
     * <p>This duplicates the {@code CONTAINS_CODE_ITEM} relationship below on purpose: the relationship is kept for graph queries/visualization, but Neo4j
     * relationships are unordered whereas the domain content list is order-sensitive ({@code CodeModule}/{@code ClassUnit#equals} compare the content lists in
     * order). The verbatim id list here is the source of truth used to rebuild the domain content in its original order.
     */
    private @Nullable List<String> contentIds;

    @Relationship(type = "CONTAINS_CODE_ITEM", direction = Relationship.Direction.OUTGOING)
    private List<CodeItemNode> content = new ArrayList<>();

    public CodeItemNode(String name, String ardocoId) {
        super(ardocoId);
        this.name = name;
    }

    protected CodeItemNode() {
    }

    @Override
    public ArchitectureType getModelType() {
        return ArchitectureType.CODE;
    }

    public void addContent(CodeItemNode child) {
        this.content.add(child);
    }

    public String getName() {
        return name;
    }

    public @Nullable String getComment() {
        return comment;
    }

    public void setComment(@Nullable String comment) {
        this.comment = comment;
    }

    public @Nullable String getParentModuleId() {
        return parentModuleId;
    }

    public void setParentModuleId(@Nullable String parentModuleId) {
        this.parentModuleId = parentModuleId;
    }

    public @Nullable List<String> getContentIds() {
        return contentIds;
    }

    public void setContentIds(@Nullable List<String> contentIds) {
        this.contentIds = contentIds;
    }

    @Override
    public String getArdocoId() {
        return ardocoId;
    }

    public List<CodeItemNode> getContent() {
        return content;
    }

    /**
     * Orders code item nodes by their id, and nodes of different classes with the same id by class name. The id is the database id, set by every
     * constructor and by Spring Data when it loads the node, so comparing by it alone keeps equals, hashCode and compareTo consistent with each other, which
     * the earlier fallback to the name could not.
     */
    @Override
    public int compareTo(CodeItemNode other) {
        int byId = ardocoId.compareTo(other.ardocoId);
        if (byId != 0) {
            return byId;
        }
        return getClass().getName().compareTo(other.getClass().getName());
    }

    /**
     * Two code item nodes are equal if they have the same class and the same id, which matches {@link #compareTo(CodeItemNode)}.
     */
    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return ardocoId.equals(((CodeItemNode) other).ardocoId);
    }

    /**
     * Derived from the id only, as {@link #equals(Object)} is.
     */
    @Override
    public int hashCode() {
        return ardocoId.hashCode();
    }
}
