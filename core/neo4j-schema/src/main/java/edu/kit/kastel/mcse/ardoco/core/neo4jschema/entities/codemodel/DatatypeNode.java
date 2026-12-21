/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;

/**
 * Graph node with the label {@code Datatype} for a datatype of a code model that is neither a class nor an interface, and base class of the nodes for
 * classes and interfaces. It keeps the ids of the owning compilation unit, of the parent datatype and of the extended, implemented and referenced
 * datatypes, the first and last source line ({@code -1} when unknown), and links to the stored datatypes with {@code EXTENDS}, {@code IMPLEMENTS} and
 * {@code REFERENCES_DATATYPE}.
 */
@Deterministic
@Node("Datatype")
public class DatatypeNode extends CodeItemNode {

    private int startLine = -1;
    private int endLine = -1;

    /**
     * The id of the compilation unit that owns this datatype, if any. Stored explicitly (see the rationale on {@link CodeItemNode#getParentModuleId()}) so it
     * is
     * preserved verbatim on a save/load round trip rather than being re-derived from the containment hierarchy.
     */
    private @Nullable String compilationUnitId;

    /**
     * The id of the parent datatype, if any. Stored explicitly for the same reason as {@link #compilationUnitId}.
     */
    private @Nullable String parentDatatypeId;

    /**
     * The raw extended/implemented/referenced datatype id lists, stored verbatim as node properties.
     *
     * <p>These duplicate the information in the {@code EXTENDS}/{@code IMPLEMENTS}/{@code REFERENCES_DATATYPE} relationships below on purpose: the
     * relationships
     * are kept for graph queries/visualization, but they can only ever point to datatypes that actually exist as nodes and they carry no ordering. The domain
     * model, however, treats these id lists verbatim (order-sensitive, possibly with ids that do not resolve), so the raw lists are persisted here to allow a
     * lossless round trip. The lists are never {@code null}; a list without entries is empty.
     */
    private List<String> extendedDataTypesIds = new ArrayList<>();
    private List<String> implementedDataTypesIds = new ArrayList<>();
    private List<String> datatypeReferencesIds = new ArrayList<>();

    @Relationship(type = "EXTENDS", direction = Relationship.Direction.OUTGOING)
    private Set<DatatypeNode> extendedTypes = new LinkedHashSet<>();

    @Relationship(type = "IMPLEMENTS", direction = Relationship.Direction.OUTGOING)
    private Set<DatatypeNode> implementedTypes = new LinkedHashSet<>();

    @Relationship(type = "REFERENCES_DATATYPE", direction = Relationship.Direction.OUTGOING)
    private Set<DatatypeNode> referencedDatatypes = new LinkedHashSet<>();

    public DatatypeNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected DatatypeNode() {
    }

    public int getStartLine() {
        return startLine;
    }

    public void setStartLine(int startLine) {
        this.startLine = startLine;
    }

    public int getEndLine() {
        return endLine;
    }

    public void setEndLine(int endLine) {
        this.endLine = endLine;
    }

    public void addExtendedType(DatatypeNode type) {
        extendedTypes.add(type);
    }

    public void addImplementedType(DatatypeNode type) {
        implementedTypes.add(type);
    }

    public void addReferencedDatatype(DatatypeNode type) {
        referencedDatatypes.add(type);
    }

    public Set<DatatypeNode> getExtendedTypes() {
        return extendedTypes;
    }

    public Set<DatatypeNode> getImplementedTypes() {
        return implementedTypes;
    }

    public Set<DatatypeNode> getReferencedDatatypes() {
        return referencedDatatypes;
    }

    public @Nullable String getCompilationUnitId() {
        return compilationUnitId;
    }

    public void setCompilationUnitId(@Nullable String compilationUnitId) {
        this.compilationUnitId = compilationUnitId;
    }

    public @Nullable String getParentDatatypeId() {
        return parentDatatypeId;
    }

    public void setParentDatatypeId(@Nullable String parentDatatypeId) {
        this.parentDatatypeId = parentDatatypeId;
    }

    public List<String> getExtendedDataTypesIds() {
        return extendedDataTypesIds;
    }

    public void setExtendedDataTypesIds(List<String> extendedDataTypesIds) {
        this.extendedDataTypesIds = extendedDataTypesIds;
    }

    public List<String> getImplementedDataTypesIds() {
        return implementedDataTypesIds;
    }

    public void setImplementedDataTypesIds(List<String> implementedDataTypesIds) {
        this.implementedDataTypesIds = implementedDataTypesIds;
    }

    public List<String> getDatatypeReferencesIds() {
        return datatypeReferencesIds;
    }

    public void setDatatypeReferencesIds(List<String> datatypeReferencesIds) {
        this.datatypeReferencesIds = datatypeReferencesIds;
    }
}
