/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.ElementIdentifier;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.PackageElement;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Type;

class ElementStorageTest {

    @Test
    void sameElementTwiceIsStoredOnce() {
        ElementStorage<Element> storage = new ElementStorage<>(Element.class);
        ElementIdentifier parent = new ElementIdentifier("Parent", "a.java", Type.CLASS);
        Element first = new Element("foo", "a.java", Type.FUNCTION, parent, 1, 2);
        Element duplicate = new Element("foo", "a.java", Type.FUNCTION, parent, 1, 2);

        storage.addElement(first);
        storage.addElement(duplicate);

        Assertions.assertEquals(1, storage.getElements().size());
        Assertions.assertTrue(storage.contains(first));
        Assertions.assertTrue(storage.contains(duplicate));
    }

    @Test
    void packageElementsWithSamePathAreStoredOnce() {
        ElementStorage<PackageElement> storage = new ElementStorage<>(PackageElement.class);
        PackageElement first = new PackageElement("edu.kit", "edu/kit");
        PackageElement samePathDifferentName = new PackageElement("kit", "edu/kit");

        storage.addElement(first);
        storage.addElement(samePathDifferentName);

        Assertions.assertEquals(1, storage.getElements().size());
        Assertions.assertEquals("edu.kit", storage.getElements().getFirst().getName());
    }

    @Test
    void differentParentsAreBothStored() {
        ElementStorage<Element> storage = new ElementStorage<>(Element.class);
        ElementIdentifier parentA = new ElementIdentifier("A", "a.java", Type.CLASS);
        ElementIdentifier parentB = new ElementIdentifier("B", "a.java", Type.CLASS);
        Element underA = new Element("foo", "a.java", Type.FUNCTION, parentA, 1, 2);
        Element underB = new Element("foo", "a.java", Type.FUNCTION, parentB, 1, 2);

        storage.addElement(underA);
        storage.addElement(underB);

        Assertions.assertEquals(2, storage.getElements().size());
    }

    @Test
    void sameIdentityDifferentLinesAreBothStored() {
        ElementStorage<Element> storage = new ElementStorage<>(Element.class);
        ElementIdentifier parent = new ElementIdentifier("Parent", "a.java", Type.CLASS);
        Element first = new Element("foo", "a.java", Type.FUNCTION, parent, 1, 2);
        Element second = new Element("foo", "a.java", Type.FUNCTION, parent, 10, 11);

        storage.addElement(first);
        storage.addElement(second);

        Assertions.assertEquals(2, storage.getElements().size());
    }

    @Test
    void insertionOrderIsPreserved() {
        ElementStorage<Element> storage = new ElementStorage<>(Element.class);
        Element a = new Element("a", "a.java", Type.FUNCTION);
        Element b = new Element("b", "a.java", Type.FUNCTION);
        Element c = new Element("c", "a.java", Type.FUNCTION);

        storage.addElement(a);
        storage.addElement(b);
        storage.addElement(c);

        Assertions.assertEquals(List.of("a", "b", "c"), storage.getElements().stream().map(Element::getName).toList());
    }

    @Test
    void listConstructorIndexesExistingElements() {
        ElementIdentifier parent = new ElementIdentifier("Parent", "a.java", Type.CLASS);
        Element existing = new Element("foo", "a.java", Type.FUNCTION, parent, 3, 4);
        ElementStorage<Element> storage = new ElementStorage<>(List.of(existing), Element.class);

        storage.addElement(new Element("foo", "a.java", Type.FUNCTION, parent, 3, 4));

        Assertions.assertEquals(1, storage.getElements().size());
    }
}
