/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureComponentModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModelWithComponentsAndInterfaces;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureInterface;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureMethod;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureComponentNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureInterfaceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureItemNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureMethodNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureModelNode;

/**
 * Converts an architecture model of ArDoCo into its graph nodes (the model node with its components, interfaces and methods) for saving, and graph nodes
 * back into an architecture model or architecture items when loading.
 */
@Deterministic
@Component
public class ArchitectureModelMapper {

    /**
     * Maps a single ArchitectureItemNode to a domain ArchitectureItem. Useful for restoring TraceLink endpoints.
     *
     * @param node the node to map
     * @return the domain object
     */
    public ArchitectureItem mapItem(ArchitectureItemNode node) {
        if (node instanceof ArchitectureComponentNode componentNode) {
            return mapComponentToDomain(componentNode, new LinkedHashMap<>(), new LinkedHashMap<>());
        } else if (node instanceof ArchitectureInterfaceNode interfaceNode) {
            return mapInterfaceToDomain(interfaceNode, new LinkedHashMap<>());
        } else if (node instanceof ArchitectureMethodNode methodNode) {
            return new ArchitectureMethod(methodNode.getName(), methodNode.getArdocoId());
        }
        throw new IllegalArgumentException("Unknown ArchitectureItemNode type: " + node.getClass().getSimpleName());
    }

    /**
     * Reconstructs the domain model from the Neo4j graph nodes.
     */
    public ArchitectureModel toDomain(ArchitectureModelNode modelNode) {
        Map<String, ArchitectureInterface> interfaceCache = new LinkedHashMap<>();
        Map<String, ArchitectureComponent> componentCache = new LinkedHashMap<>();

        // Restore all Interfaces
        List<ArchitectureInterface> interfaces = new ArrayList<>();
        for (ArchitectureInterfaceNode ifaceNode : modelNode.getInterfaces()) {
            ArchitectureInterface domainInterface = mapInterfaceToDomain(ifaceNode, interfaceCache);
            interfaces.add(domainInterface);
        }

        // Restore all Components and subcomponents
        List<ArchitectureComponent> components = new ArrayList<>();
        for (ArchitectureComponentNode compNode : modelNode.getComponents()) {
            ArchitectureComponent domainComponent = mapComponentToDomain(compNode, componentCache, interfaceCache);
            components.add(domainComponent);
        }

        List<ArchitectureItem> content = inStoredOrder(modelNode.getContentIds(), components, interfaces);

        ArchitectureModelWithComponentsAndInterfaces baseModel = new ArchitectureModelWithComponentsAndInterfaces(modelNode.getModelId(), content);

        String storedType = modelNode.getMetamodel();
        if (Metamodel.ARCHITECTURE_WITH_COMPONENTS.name().equals(storedType)) {
            return new ArchitectureComponentModel(modelNode.getModelId(), baseModel);
        }

        return baseModel;
    }

    /**
     * Orders the content as the stored content list does. Items the list does not name follow in their earlier order, components first: a model with
     * only components lists no interfaces, and a model stored before the list was kept has no list.
     */
    private static List<ArchitectureItem> inStoredOrder(@Nullable List<String> contentIds, List<ArchitectureComponent> components,
            List<ArchitectureInterface> interfaces) {
        Map<String, ArchitectureItem> remaining = new LinkedHashMap<>();
        for (ArchitectureComponent component : components) {
            remaining.putIfAbsent(component.getId(), component);
        }
        for (ArchitectureInterface iface : interfaces) {
            remaining.putIfAbsent(iface.getId(), iface);
        }
        List<ArchitectureItem> content = new ArrayList<>();
        if (contentIds != null) {
            for (String id : contentIds) {
                ArchitectureItem item = remaining.remove(id);
                if (item != null) {
                    content.add(item);
                }
            }
        }
        content.addAll(remaining.values());
        return content;
    }

    public ArchitectureModelNode toNode(ArchitectureModel model) {
        ArchitectureModelNode node = new ArchitectureModelNode(model.getId(), model instanceof ArchitectureComponentModel ?
                Metamodel.ARCHITECTURE_WITH_COMPONENTS.name() :
                Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES.name());
        node.setContentIds(new ArrayList<>(model.getContent().stream().map(ArchitectureItem::getId).toList()));

        Map<String, ArchitectureComponentNode> componentCache = new LinkedHashMap<>();
        Map<String, ArchitectureInterfaceNode> interfaceCache = new LinkedHashMap<>();

        for (ArchitectureItem item : model.getContent()) {
            if (item instanceof ArchitectureComponent comp) {
                node.addComponent(mapComponentToNode(comp, componentCache, interfaceCache));
            } else if (item instanceof ArchitectureInterface iface) {
                node.addInterface(mapInterfaceToNode(iface, interfaceCache));
            }
        }
        return node;
    }

    private ArchitectureInterface mapInterfaceToDomain(ArchitectureInterfaceNode node, Map<String, ArchitectureInterface> cache) {
        if (cache.containsKey(node.getArdocoId())) {
            return cache.get(node.getArdocoId());
        }

        SortedSet<ArchitectureMethod> methods = new TreeSet<>();
        for (ArchitectureMethodNode methodNode : node.getMethodSignatures()) {
            methods.add(new ArchitectureMethod(methodNode.getName(), methodNode.getArdocoId()));
        }

        ArchitectureInterface domainInterface = new ArchitectureInterface(node.getName(), node.getArdocoId(), methods);

        cache.put(node.getArdocoId(), domainInterface);
        return domainInterface;
    }

    private ArchitectureComponent mapComponentToDomain(ArchitectureComponentNode node, Map<String, ArchitectureComponent> compCache,
            Map<String, ArchitectureInterface> ifaceCache) {
        if (compCache.containsKey(node.getArdocoId())) {
            return compCache.get(node.getArdocoId());
        }

        // Recursively map Subcomponents
        SortedSet<ArchitectureComponent> subcomponents = new TreeSet<>();
        for (ArchitectureComponentNode subNode : node.getSubcomponents()) {
            subcomponents.add(mapComponentToDomain(subNode, compCache, ifaceCache));
        }

        // Resolve Provided Interfaces
        SortedSet<ArchitectureInterface> provided = new TreeSet<>();
        for (ArchitectureInterfaceNode ifaceNode : node.getProvidedInterfaces()) {
            provided.add(mapInterfaceToDomain(ifaceNode, ifaceCache));
        }

        // Resolve Required Interfaces
        SortedSet<ArchitectureInterface> required = new TreeSet<>();
        for (ArchitectureInterfaceNode ifaceNode : node.getRequiredInterfaces()) {
            required.add(mapInterfaceToDomain(ifaceNode, ifaceCache));
        }

        ArchitectureComponent domainComponent = new ArchitectureComponent(node.getName(), node.getArdocoId(), subcomponents, provided, required, node
                .getType());

        compCache.put(node.getArdocoId(), domainComponent);
        return domainComponent;
    }

    private ArchitectureComponentNode mapComponentToNode(ArchitectureComponent domainComp, Map<String, ArchitectureComponentNode> compCache,
            Map<String, ArchitectureInterfaceNode> interfaceCache) {

        if (compCache.containsKey(domainComp.getId())) {
            return compCache.get(domainComp.getId());
        }

        ArchitectureComponentNode node = new ArchitectureComponentNode(domainComp.getName(), domainComp.getType().orElseThrow(), domainComp.getId());
        compCache.put(domainComp.getId(), node);

        // recursively map Subcomponents
        for (ArchitectureComponent sub : domainComp.getSubcomponents()) {
            node.addSubcomponent(mapComponentToNode(sub, compCache, interfaceCache));
        }

        // Map Provided Interfaces
        for (ArchitectureInterface iface : domainComp.getProvidedInterfaces()) {
            node.addProvidedInterface(mapInterfaceToNode(iface, interfaceCache));
        }

        // Map Required Interfaces
        for (ArchitectureInterface iface : domainComp.getRequiredInterfaces()) {
            node.addRequiredInterface(mapInterfaceToNode(iface, interfaceCache));
        }

        return node;
    }

    private ArchitectureInterfaceNode mapInterfaceToNode(ArchitectureInterface domainInterface, Map<String, ArchitectureInterfaceNode> ifaceCache) {
        if (ifaceCache.containsKey(domainInterface.getId())) {
            return ifaceCache.get(domainInterface.getId());
        }

        ArchitectureInterfaceNode node = new ArchitectureInterfaceNode(domainInterface.getName(), domainInterface.getType().orElse(null), domainInterface
                .getId());
        ifaceCache.put(domainInterface.getId(), node);

        for (ArchitectureMethod method : domainInterface.getMethodSignatures()) {
            ArchitectureMethodNode methodNode = new ArchitectureMethodNode(method.getName(), method.getId());
            node.addMethodSignature(methodNode);
        }
        return node;
    }
}
