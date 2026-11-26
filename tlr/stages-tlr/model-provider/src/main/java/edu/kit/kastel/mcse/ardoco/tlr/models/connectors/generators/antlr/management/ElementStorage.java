/* Licensed under MIT 2025-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.PackageElement;

/**
 * This class is used to store elements of a specific element object. It is used to store
 * elements of the same element object in a list and to retrieve them based on their
 * identifier and/or parent identifier.
 */
@Deterministic
public class ElementStorage<T extends Element> {
    private final Class<T> classType;
    private final List<T> elements;
    /**
     * O(1) duplicate index matching {@link List#contains}/{@link Element#equals}:
     * {@code "PKG:" + path} for {@link PackageElement}; otherwise
     * {@code (identifier, parentIdentifier, startLine, endLine)}.
     */
    private final LinkedHashMap<Object, Boolean> membershipIndex;

    public ElementStorage(List<T> elements, Class<T> classType) {
        this.elements = elements;
        this.classType = classType;
        this.membershipIndex = new LinkedHashMap<>();
        for (T element : elements) {
            if (element != null) {
                membershipIndex.put(membershipKey(element), Boolean.TRUE);
            }
        }
    }

    public ElementStorage(Class<T> classType) {
        this.classType = classType;
        this.elements = new ArrayList<>();
        this.membershipIndex = new LinkedHashMap<>();
    }

    public Class<T> getClassType() {
        return classType;
    }

    public void addElement(@Nullable T element) {
        if (element == null) {
            return;
        }
        Object key = membershipKey(element);
        if (membershipIndex.putIfAbsent(key, Boolean.TRUE) != null) {
            return;
        }
        this.elements.add(element);
    }

    public void addElements(List<T> elements) {
        for (T element : elements) {
            addElement(element);
        }
    }

    public @Nullable T getElement(ElementIdentifier identifier) {
        for (T element : elements) {
            if (isElementWithIdentifier(element, identifier)) {
                return element;
            }
        }
        return null;
    }

    public List<T> getElements() {
        return elements;
    }

    public boolean contains(Element element) {
        // List#contains uses Element.equals (asymmetric for PackageElement); do not use the index.
        return elements.contains(element);
    }

    /**
     * Returns all elements that have the given parent identifier.
     *
     * @param identifier The parent identifier to search for.
     * @return A list of elements that have the given parent identifier.
     */
    public List<T> getContentOfIdentifier(ElementIdentifier identifier) {
        List<T> elementsWithMatchingParentIdentifier = new ArrayList<>();

        for (T element : elements) {
            if (isElementWithParentIdentifier(element, identifier)) {
                elementsWithMatchingParentIdentifier.add(element);
            }
        }
        return elementsWithMatchingParentIdentifier;
    }

    public List<T> getElementsWithoutParentIdentifier() {
        List<T> elementsWithoutParentIdentifier = new ArrayList<>();

        for (T element : elements) {
            if (element.getParentIdentifier() == null) {
                elementsWithoutParentIdentifier.add(element);
            }
        }
        return elementsWithoutParentIdentifier;
    }

    private static Object membershipKey(Element element) {
        if (element instanceof PackageElement) {
            return "PKG:" + element.getPath();
        }
        // Element.equals compares identifier, parent, startLine, and endLine.
        return new IdParentKey(element.getIdentifier(), element.getParentIdentifier(), element.getStartLine(), element.getEndLine());
    }

    private boolean isElementWithIdentifier(T element, @Nullable ElementIdentifier identifier) {
        return identifier != null && element.getIdentifier().equals(identifier);
    }

    private boolean isElementWithParentIdentifier(T element, @Nullable ElementIdentifier parentIdentifier) {
        return (parentIdentifier == null && element.getParentIdentifier() == null) || (element.getParentIdentifier() != null && element.getParentIdentifier()
                .equals(parentIdentifier));
    }

    private record IdParentKey(ElementIdentifier identifier, @Nullable ElementIdentifier parentIdentifier, int startLine, int endLine) {
    }
}
