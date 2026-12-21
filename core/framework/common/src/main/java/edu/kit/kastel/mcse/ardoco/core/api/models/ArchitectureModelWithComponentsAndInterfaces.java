/* Licensed under MIT 2023-2026. */
package edu.kit.kastel.mcse.ardoco.core.api.models;

import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureInterface;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;

/**
 * Represents an architecture model. This model contains architecture items, including components and interfaces.
 */
public final class ArchitectureModelWithComponentsAndInterfaces extends ArchitectureModel {

    private final List<ArchitectureItem> content;

    /**
     * Creates a new architecture model.
     *
     * @param content the content of the architecture model
     */
    public ArchitectureModelWithComponentsAndInterfaces(List<ArchitectureItem> content) {
        super();
        validateContent(content);
        this.content = content;
    }

    /**
     * Creates a new architecture model with the specified identifier. (Used for knowledge-graph reconstruction)
     *
     * @param id      the identifier of the architecture model
     * @param content the content of the architecture model
     */
    public ArchitectureModelWithComponentsAndInterfaces(String id, List<ArchitectureItem> content) {
        super(id);
        validateContent(content);
        this.content = content;
    }

    private void validateContent(List<ArchitectureItem> content) {
        for (ArchitectureItem item : content) {
            if (!(item instanceof ArchitectureComponent || item instanceof ArchitectureInterface)) {
                throw new IllegalArgumentException("Architecture items must be of type ArchitectureComponent, ArchitectureInterface");
            }
        }
    }

    /**
     * Returns the content of the architecture model.
     *
     * @return list of architecture items
     */
    @Override
    public List<ArchitectureItem> getContent() {
        return this.content;
    }

    /**
     * Returns the endpoints of this model. This method returns the architecture items as endpoints, which include components and interfaces.
     *
     * @return list of architecture items
     */
    @Override
    public List<ArchitectureItem> getEndpoints() {
        return this.getContent();
    }

    /**
     * Returns the metamodel of this architecture model.
     *
     * @return the metamodel
     */
    @Override
    public Metamodel getMetamodel() {
        return Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES;
    }

    /**
     * Returns the type identifiers of the architecture items in this model.
     *
     * @return sorted set of type identifiers
     */
    @Override
    public SortedSet<String> getTypeIdentifiers() {

        SortedSet<String> identifiers = new TreeSet<>();

        for (var item : getContent()) {
            if (item.getType().isPresent()) {
                identifiers.add(item.getType().orElseThrow());
                identifiers.addAll(item.getTypeParts().toList());
            }
        }
        return identifiers;

    }

    /**
     * Checks equality with another object.
     *
     * @param o the object to compare
     * @return true if equal, false otherwise
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ArchitectureModelWithComponentsAndInterfaces that)) {
            return false;
        }
        return this.content.equals(that.content);
    }

    /**
     * Returns the hash code for this architecture model.
     *
     * @return hash code
     */
    @Override
    public int hashCode() {
        int result = super.hashCode();
        return 31 * result + this.content.hashCode();
    }

}
