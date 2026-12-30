/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedSet;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherBatches;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureComponentNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureInterfaceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureItemNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureMethodNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureModelNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.ArchitectureModelMapper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.architecturemodel.ArchitectureModelRepository;

/**
 * Writes architecture models into the graph and reads them back. A save replaces any stored model of the same metamodel and writes the model's nodes and
 * relationships with batched Cypher; the service also loads a model, lists the stored metamodels and deletes a model.
 */
@Deterministic
@Service
public class ArchitecturePersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(ArchitecturePersistenceService.class);
    private static final String ARDOCO_ID = "ardocoId";
    private static final String ITEM_LABELS = "ArchitectureItem:Traceable";

    private final ArchitectureModelRepository repository;
    private final ArchitectureModelMapper mapper;
    private final Neo4jClient neo4jClient;

    public ArchitecturePersistenceService(ArchitectureModelRepository repository, ArchitectureModelMapper mapper, Neo4jClient neo4jClient) {
        this.repository = repository;
        this.mapper = mapper;
        this.neo4jClient = neo4jClient;
    }

    /**
     * Deletes a specific architecture model by its metamodel type. Note: This assumes one model per metamodel type. If multiple models exist for the same
     * metamodel, it will delete all of them. If no model is found for the given metamodel, it does nothing.
     *
     * @param metamodel The metamodel type of the architecture model(s) to be deleted from the database.
     */
    @Transactional
    public void deleteArchitectureModel(Metamodel metamodel) {
        List<ArchitectureModelNode> nodes = repository.findAll();
        for (ArchitectureModelNode node : nodes) {
            if (metamodel.name().equals(node.getMetamodel())) {
                repository.deleteByModelId(node.getModelId());
            }
        }
    }

    /**
     * Saves the given architecture model. This method first deletes every stored architecture model of the same metamodel and any stored model with
     * the same ID, each with its components, interfaces, methods and their inconsistencies, so that stale data is not retained. A second model of the
     * same metamodel thus replaces the first one, as it does in memory mode, where the model states keep one model per metamodel. Then, it converts
     * the domain model into a node entity using the ArchitectureModelMapper and persists it via targeted, batched Cypher.
     *
     * @param model The domain ArchitectureModel object to be saved into the database.
     */
    @Transactional
    public void saveArchitectureModel(ArchitectureModel model) {
        ArchitectureModelNode modelNode = mapper.toNode(model);
        for (String storedModelId : findModelIds(modelNode.getMetamodel())) {
            repository.deleteByModelId(storedModelId);
        }
        repository.deleteByModelId(model.getId());
        persistArchitectureModelBatched(modelNode);
    }

    private List<String> findModelIds(String metamodel) {
        return new ArrayList<>(neo4jClient.query("MATCH (m:ArchitectureModel {metamodel: $metamodel}) RETURN m.modelId AS modelId ORDER BY modelId")
                .bind(metamodel)
                .to("metamodel")
                .fetchAs(String.class)
                .all());
    }

    /**
     * Persists the already-built {@link ArchitectureModelNode} graph (see {@link ArchitectureModelMapper#toNode}) via targeted, batched Cypher instead of
     * {@code repository.save(ArchitectureModelNode)}, following the code model's pattern ({@link CodePersistenceService#saveCodeModel}). {@code toNode}
     * already de-duplicates components/interfaces by {@code ardocoId}; this method only replaces the final persistence step.
     */
    private void persistArchitectureModelBatched(ArchitectureModelNode modelNode) {
        neo4jClient.query("CREATE (m:ArchitectureModel {id: $id, modelId: $modelId, metamodel: $metamodel, contentIds: $contentIds})")
                .bind(UUID.randomUUID().toString())
                .to("id")
                .bind(modelNode.getModelId())
                .to("modelId")
                .bind(modelNode.getMetamodel())
                .to("metamodel")
                .bind(Objects.requireNonNull(modelNode.getContentIds(), "the mapper sets the content list of every model it maps"))
                .to("contentIds")
                .run();

        // Components are only reachable from the model as top-level content; interfaces and methods can additionally be reachable only
        // transitively (e.g. an interface that is merely provided/required by a component, not a top-level model item) - collect both by walking
        // the graph. Each node is kept once, in the order in which the walk first reaches it, so every run writes the rows in the same order
        // (toNode's caches are keyed by ardocoId, so no two distinct nodes share one here).
        Collection<ArchitectureComponentNode> components = collectReachable(modelNode.getComponents(), ArchitectureComponentNode::getSubcomponents);

        Map<ArchitectureInterfaceNode, Boolean> interfaces = new LinkedHashMap<>();
        for (ArchitectureInterfaceNode iface : modelNode.getInterfaces()) {
            interfaces.put(iface, Boolean.TRUE);
        }
        for (ArchitectureComponentNode component : components) {
            for (ArchitectureInterfaceNode iface : component.getProvidedInterfaces()) {
                interfaces.put(iface, Boolean.TRUE);
            }
            for (ArchitectureInterfaceNode iface : component.getRequiredInterfaces()) {
                interfaces.put(iface, Boolean.TRUE);
            }
        }

        Map<ArchitectureMethodNode, Boolean> methods = new LinkedHashMap<>();
        for (ArchitectureInterfaceNode iface : interfaces.keySet()) {
            for (ArchitectureMethodNode method : iface.getMethodSignatures()) {
                methods.put(method, Boolean.TRUE);
            }
        }

        CypherBatches.createNodesByLabel(neo4jClient, "ArchitectureComponent:ArchitectureItem:Traceable", componentProps(components));
        CypherBatches.createNodesByLabel(neo4jClient, "ArchitectureInterface:ArchitectureItem:Traceable", interfaceProps(interfaces.keySet()));
        CypherBatches.createNodesByLabel(neo4jClient, "ArchitectureMethod:ArchitectureItem:Traceable", methodProps(methods.keySet()));

        LinkTargetErrors errors = new LinkTargetErrors("ArchitectureModel " + modelNode.getModelId());
        createModelToItemEdges("HAS_COMPONENT", modelNode.getModelId(), modelNode.getComponents().stream().map(ArchitectureComponentNode::getArdocoId).toList(),
                errors);
        createModelToItemEdges("HAS_INTERFACE", modelNode.getModelId(), modelNode.getInterfaces().stream().map(ArchitectureInterfaceNode::getArdocoId).toList(),
                errors);

        List<Map<String, Object>> subcomponentEdges = new ArrayList<>();
        List<Map<String, Object>> providesEdges = new ArrayList<>();
        List<Map<String, Object>> requiresEdges = new ArrayList<>();
        for (ArchitectureComponentNode component : components) {
            addEdges(subcomponentEdges, component.getArdocoId(), component.getSubcomponents());
            addEdges(providesEdges, component.getArdocoId(), component.getProvidedInterfaces());
            addEdges(requiresEdges, component.getArdocoId(), component.getRequiredInterfaces());
        }
        List<Map<String, Object>> methodEdges = new ArrayList<>();
        for (ArchitectureInterfaceNode iface : interfaces.keySet()) {
            addEdges(methodEdges, iface.getArdocoId(), iface.getMethodSignatures());
        }

        createTraceableToTraceableEdges("HAS_SUBCOMPONENT", subcomponentEdges, errors);
        createTraceableToTraceableEdges("PROVIDES_INTERFACE", providesEdges, errors);
        createTraceableToTraceableEdges("REQUIRES_INTERFACE", requiresEdges, errors);
        createTraceableToTraceableEdges("HAS_METHOD", methodEdges, errors);
        errors.throwIfAny(logger);
    }

    /** Breadth-first walk from {@code roots}, following {@code children}; returns each reached node once, in the order it is first reached. */
    private static <T> Collection<T> collectReachable(Collection<T> roots, java.util.function.Function<T, Collection<T>> children) {
        Map<T, Boolean> visited = new LinkedHashMap<>();
        Deque<T> stack = new ArrayDeque<>(roots);
        while (!stack.isEmpty()) {
            T node = stack.pop();
            if (visited.put(node, Boolean.TRUE) != null) {
                continue;
            }
            stack.addAll(children.apply(node));
        }
        return visited.keySet();
    }

    private static Collection<Map<String, Object>> componentProps(Collection<ArchitectureComponentNode> components) {
        List<Map<String, Object>> props = new ArrayList<>(components.size());
        for (ArchitectureComponentNode c : components) {
            Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put(ARDOCO_ID, c.getArdocoId());
            CypherBatches.putIfNotNull(item, "name", c.getName());
            CypherBatches.putIfNotNull(item, "type", c.getType());
            props.add(item);
        }
        return props;
    }

    private static Collection<Map<String, Object>> interfaceProps(Collection<ArchitectureInterfaceNode> interfaces) {
        List<Map<String, Object>> props = new ArrayList<>(interfaces.size());
        for (ArchitectureInterfaceNode i : interfaces) {
            Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put(ARDOCO_ID, i.getArdocoId());
            CypherBatches.putIfNotNull(item, "name", i.getName());
            CypherBatches.putIfNotNull(item, "type", i.getType());
            props.add(item);
        }
        return props;
    }

    private static Collection<Map<String, Object>> methodProps(Collection<ArchitectureMethodNode> methods) {
        List<Map<String, Object>> props = new ArrayList<>(methods.size());
        for (ArchitectureMethodNode m : methods) {
            Map<String, Object> item = new java.util.LinkedHashMap<>();
            item.put(ARDOCO_ID, m.getArdocoId());
            CypherBatches.putIfNotNull(item, "name", m.getName());
            props.add(item);
        }
        return props;
    }

    private static void addEdges(List<Map<String, Object>> edges, String sourceId, Collection<? extends ArchitectureItemNode> targets) {
        for (ArchitectureItemNode target : targets) {
            edges.add(Map.of("sourceId", sourceId, "targetId", target.getArdocoId()));
        }
    }

    private void createModelToItemEdges(String relationshipType, String modelId, List<String> itemIds, LinkTargetErrors errors) {
        EdgeWriter.writeModelToItemEdges(neo4jClient, "ArchitectureModel", ITEM_LABELS, relationshipType, modelId, itemIds, errors);
    }

    private void createTraceableToTraceableEdges(String relationshipType, List<Map<String, Object>> edges, LinkTargetErrors errors) {
        EdgeWriter.writeItemToItemEdges(neo4jClient, ITEM_LABELS, ITEM_LABELS, relationshipType, edges, errors);
    }

    /**
     * Loads an architecture model from the database based on the provided metamodel type.
     *
     * @param metamodel The metamodel type used to locate the ArchitectureModelNode in the database. A save replaces an earlier model of the same
     *                  metamodel, so there is at most one.
     * @return the stored model, or an empty Optional if no model of the given metamodel is stored
     */
    @Transactional(readOnly = true)
    public Optional<ArchitectureModel> loadArchitectureModel(Metamodel metamodel) {
        List<ArchitectureModelNode> nodes = repository.findAll();
        for (ArchitectureModelNode node : nodes) {
            if (node.getMetamodel().equals(metamodel.name())) {
                return Optional.of(mapper.toDomain(node));
            }
        }
        return Optional.empty();
    }

    /**
     * Retrieves a sorted set of all metamodel types for which architecture models are currently stored in the database.
     *
     * @return A sorted set of Metamodel enums representing the types of architecture models available in the database. If no models are stored, it returns an
     *         empty set.
     */
    @Transactional(readOnly = true)
    public SortedSet<Metamodel> getStoredArchitectureModelMetamodels() {
        SortedSet<Metamodel> available = new java.util.TreeSet<>();
        List<ArchitectureModelNode> archNodes = repository.findAll();
        for (ArchitectureModelNode node : archNodes) {
            available.add(Metamodel.valueOf(node.getMetamodel()));
        }
        return available;
    }

}
