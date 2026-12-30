/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.TreeSet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureComponentNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureInterfaceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureItemNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureMethodNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.ClassUnitNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.CodeItemNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.InterfaceUnitNode;

/**
 * Checks that equals, hashCode and compareTo of the architecture nodes and the code item nodes depend only on the class and the id, so that the three
 * agree with each other.
 */
class GraphNodeIdentityTest {

    @Test
    @DisplayName("Two nodes of the same class with the same id are equal, have the same hash code and compare as 0")
    void sameClassAndIdMeansEqual() {
        ArchitectureComponentNode component = new ArchitectureComponentNode("Store", "component", "id_1");
        ArchitectureComponentNode componentCopy = new ArchitectureComponentNode("Other", "other", "id_1");
        assertEqualNodes(component, componentCopy);
        Assertions.assertEquals(0, component.compareTo(componentCopy));

        ArchitectureInterfaceNode iface = new ArchitectureInterfaceNode("IStore", "interface", "id_1");
        ArchitectureInterfaceNode ifaceCopy = new ArchitectureInterfaceNode("IOther", null, "id_1");
        assertEqualNodes(iface, ifaceCopy);
        Assertions.assertEquals(0, iface.compareTo(ifaceCopy));

        ArchitectureMethodNode method = new ArchitectureMethodNode("store", "id_1");
        ArchitectureMethodNode methodCopy = new ArchitectureMethodNode("other", "id_1");
        assertEqualNodes(method, methodCopy);
        Assertions.assertEquals(0, method.compareTo(methodCopy));

        ClassUnitNode classUnit = new ClassUnitNode("Store", "id_1");
        ClassUnitNode classUnitCopy = new ClassUnitNode("Other", "id_1");
        assertEqualNodes(classUnit, classUnitCopy);
        Assertions.assertEquals(0, classUnit.compareTo(classUnitCopy));
    }

    @Test
    @DisplayName("Nodes of different classes with the same id are not equal and do not compare as 0")
    void sameIdDifferentClassIsNotEqual() {
        ArchitectureComponentNode component = new ArchitectureComponentNode("Store", "component", "id_1");
        ArchitectureInterfaceNode iface = new ArchitectureInterfaceNode("Store", "interface", "id_1");
        ArchitectureMethodNode method = new ArchitectureMethodNode("Store", "id_1");
        Assertions.assertNotEquals(component, iface);
        Assertions.assertNotEquals(iface, method);
        Assertions.assertNotEquals(method, component);
        TreeSet<ArchitectureItemNode> architectureItems = new TreeSet<>(List.of(method, iface, component));
        Assertions.assertEquals(List.of(component, iface, method), List.copyOf(architectureItems));

        ClassUnitNode classUnit = new ClassUnitNode("Store", "id_1");
        InterfaceUnitNode interfaceUnit = new InterfaceUnitNode("Store", "id_1");
        Assertions.assertNotEquals(classUnit, interfaceUnit);
        Assertions.assertNotEquals(0, classUnit.compareTo(interfaceUnit));
        Assertions.assertEquals(-Integer.signum(classUnit.compareTo(interfaceUnit)), Integer.signum(interfaceUnit.compareTo(classUnit)));
    }

    @Test
    @DisplayName("Nodes with different ids are not equal and are ordered by id, whatever their names")
    void differentIdsAreOrderedById() {
        ArchitectureComponentNode firstComponent = new ArchitectureComponentNode("Zeta", "component", "id_1");
        ArchitectureComponentNode secondComponent = new ArchitectureComponentNode("Alpha", "component", "id_2");
        assertOrderedById(firstComponent, secondComponent, firstComponent.compareTo(secondComponent), secondComponent.compareTo(firstComponent));

        ArchitectureInterfaceNode firstInterface = new ArchitectureInterfaceNode("Zeta", null, "id_1");
        ArchitectureInterfaceNode secondInterface = new ArchitectureInterfaceNode("Alpha", null, "id_2");
        assertOrderedById(firstInterface, secondInterface, firstInterface.compareTo(secondInterface), secondInterface.compareTo(firstInterface));

        ArchitectureMethodNode firstMethod = new ArchitectureMethodNode("zeta", "id_1");
        ArchitectureMethodNode secondMethod = new ArchitectureMethodNode("alpha", "id_2");
        assertOrderedById(firstMethod, secondMethod, firstMethod.compareTo(secondMethod), secondMethod.compareTo(firstMethod));

        ClassUnitNode firstClassUnit = new ClassUnitNode("Zeta", "id_1");
        ClassUnitNode secondClassUnit = new ClassUnitNode("Alpha", "id_2");
        assertOrderedById(firstClassUnit, secondClassUnit, firstClassUnit.compareTo(secondClassUnit), secondClassUnit.compareTo(firstClassUnit));
    }

    @Test
    @DisplayName("A LinkedHashSet keeps one node per id, in the order the ids were first added")
    void linkedHashSetKeepsOneNodePerId() {
        ArchitectureComponentNode store = new ArchitectureComponentNode("Store", "component", "id_2");
        ArchitectureComponentNode storeCopy = new ArchitectureComponentNode("Store", "component", "id_2");
        ArchitectureComponentNode cart = new ArchitectureComponentNode("Cart", "component", "id_1");
        LinkedHashSet<ArchitectureComponentNode> components = new LinkedHashSet<>(List.of(store, cart, storeCopy));
        Assertions.assertEquals(List.of(store, cart), List.copyOf(components));

        ClassUnitNode storeClass = new ClassUnitNode("Store", "id_2");
        ClassUnitNode storeClassCopy = new ClassUnitNode("Store", "id_2");
        ClassUnitNode cartClass = new ClassUnitNode("Cart", "id_1");
        LinkedHashSet<CodeItemNode> codeItems = new LinkedHashSet<>(List.of(storeClass, cartClass, storeClassCopy));
        Assertions.assertEquals(List.of(storeClass, cartClass), List.copyOf(codeItems));
    }

    @Test
    @DisplayName("A TreeSet of nodes with mixed ids keeps them in id order")
    void treeSetOfMixedIdsKeepsIdOrder() {
        ArchitectureMethodNode method = new ArchitectureMethodNode("store", "id_1");
        ArchitectureInterfaceNode iface = new ArchitectureInterfaceNode("IStore", null, "id_2");
        ArchitectureComponentNode component = new ArchitectureComponentNode("Store", "component", "id_3");
        TreeSet<ArchitectureItemNode> architectureItems = new TreeSet<>(List.of(component, method, iface));
        Assertions.assertEquals(List.of(method, iface, component), List.copyOf(architectureItems));

        InterfaceUnitNode interfaceUnit = new InterfaceUnitNode("IStore", "id_a");
        ClassUnitNode classUnit = new ClassUnitNode("Store", "id_b");
        CodeItemNode codeItem = new CodeItemNode("store", "id_c");
        TreeSet<CodeItemNode> codeItems = new TreeSet<>(List.of(codeItem, classUnit, interfaceUnit));
        Assertions.assertEquals(List.of(interfaceUnit, classUnit, codeItem), List.copyOf(codeItems));
    }

    private static void assertEqualNodes(Object node, Object copy) {
        Assertions.assertEquals(node, copy);
        Assertions.assertEquals(copy, node);
        Assertions.assertEquals(node.hashCode(), copy.hashCode());
    }

    private static void assertOrderedById(Object first, Object second, int firstToSecond, int secondToFirst) {
        Assertions.assertNotEquals(first, second);
        Assertions.assertTrue(firstToSecond < 0, "the node with the smaller id comes first");
        Assertions.assertTrue(secondToFirst > 0, "the node with the larger id comes second");
    }
}
