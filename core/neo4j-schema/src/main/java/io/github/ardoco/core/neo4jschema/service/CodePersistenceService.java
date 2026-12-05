/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeFile;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import io.github.ardoco.core.neo4jschema.CypherRows;
import io.github.ardoco.core.neo4jschema.entities.codemodel.ClassUnitNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodeAssemblyNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodeCompilationUnitNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodeItemNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodeModelNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodeModuleNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodePackageNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.ControlElementNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.DatatypeNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.InterfaceUnitNode;
import io.github.ardoco.core.neo4jschema.mapper.CodeModelMapper;
import io.github.ardoco.core.neo4jschema.repository.codemodel.CodeModelRepository;
import tools.jackson.databind.ObjectMapper;

@Service
public class CodePersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(CodePersistenceService.class);
    private static final String MODEL_ID = "modelId";
    private static final String LANGUAGE = "language";
    private static final String ARDOCO_ID = "ardocoId";
    private static final String COMPILATION_UNIT_ID = "compilationUnitId";
    private static final String PROPS = "props";
    private static final String PATH_ELEMENTS = "pathElements";
    private static final String EXTENSION = "extension";
    private static final String SOURCE_ID = "sourceId";
    private static final String TARGET_ID = "targetId";
    private static final ObjectMapper OBJECT_MAPPER = JsonHandling.createObjectMapper();

    private final CodeModelRepository repository;
    private final CodeModelMapper mapper;
    private final Neo4jClient neo4jClient;

    public CodePersistenceService(CodeModelRepository repository, CodeModelMapper mapper, Neo4jClient neo4jClient) {
        this.repository = repository;
        this.mapper = mapper;
        this.neo4jClient = neo4jClient;
    }

    /**
     * Deletes a specific code model by its metamodel type. Note: This assumes one model per metamodel type.
     *
     * @param metamodel The metamodel type of the code model(s) to be deleted from the database.
     */
    @Transactional
    public void deleteCodeModel(Metamodel metamodel) {
        repository.deleteByMetamodel(metamodel.name());
    }

    /**
     * Retrieves a sorted set of all metamodel types for which code models are currently stored in the database. If any unknown metamodel types are encountered
     * (i.e., those that cannot be mapped to the Metamodel enum), a warning is logged, and those entries are skipped.
     *
     * @return A SortedSet of Metamodel enum values representing the types of code models available in the database.
     */
    @Transactional(readOnly = true)
    public SortedSet<Metamodel> getStoredCodeModelMetamodels() {
        SortedSet<Metamodel> available = new java.util.TreeSet<>();
        List<CodeModelNode> archNodes = repository.findAll();
        for (CodeModelNode node : archNodes) {
            available.add(Metamodel.valueOf(node.getMetamodel()));
        }
        return available;
    }

    /**
     * Loads a code model from the database based on the provided metamodel type. If multiple models exist for the same metamodel, it returns the first one
     * found. If no model is found for the given metamodel, it returns null.
     *
     * @param metamodel The metamodel type used to locate the CodeModelNode in the database.
     * @return The fist CodeModel found for the given metamodel type, or null if no such model exists.
     */
    @Transactional(readOnly = true)
    public Optional<CodeModel> loadCodeModel(Metamodel metamodel) {
        // Spring Data Neo4j's default findAll() does not reliably hydrate the deeply self-referential CONTAINS_CODE_ITEM tree: for large code models the nested
        // children are silently truncated (only the shallow part of the graph is materialized). Instead of relying on SDN's depth-limited traversal, we load every
        // item that belongs to the model (via HAS_REPOSITORY_ITEM) as a flat node and rebuild all associations (content order, parent/compilation-unit/parent-
        // datatype ids, datatype-reference lists) from the verbatim node properties, then reuse CodeModelMapper#toDomain(CodeModelNode). Because
        // CodeItemNode#ardocoId is the @Id, nodes are rewired purely by id. The CONTAINS_CODE_ITEM / EXTENDS / ... relationships still exist in the graph for
        // querying, but they are not needed here because the ordered/nullable state lives in the properties.
        List<String> modelIds = new ArrayList<>(neo4jClient.query("MATCH (m:CodeModel {metamodel: $mt}) RETURN m.modelId AS modelId ORDER BY modelId")
                .bind(metamodel.name())
                .to("mt")
                .fetchAs(String.class)
                .mappedBy((typeSystem, neo4jRecord) -> neo4jRecord.get(MODEL_ID).asString(null))
                .all());
        modelIds.removeIf(java.util.Objects::isNull);
        if (modelIds.isEmpty()) {
            return Optional.empty();
        }
        String modelId = modelIds.get(0);
        if (modelIds.size() > 1) {
            logger.warn("{} code models stored for metamodel {} ({}); loading only {}", modelIds.size(), metamodel, modelIds, modelId);
        }

        // 1) Every code item that belongs to the model (via HAS_REPOSITORY_ITEM), independent of hierarchy reachability.
        Collection<Map<String, Object>> itemRows = neo4jClient.query("""
                MATCH (m:CodeModel {modelId: $modelId})-[:HAS_REPOSITORY_ITEM]->(n:CodeItem)
                RETURN n.ardocoId AS id, labels(n) AS labels, properties(n) AS props
                """).bind(modelId).to(MODEL_ID).fetch().all();

        Map<String, CodeItemNode> nodeMap = new HashMap<>();
        String itemContext = "code item of model " + modelId;
        for (Map<String, Object> row : itemRows) {
            String id = CypherRows.required(row, "id", String.class, itemContext);
            // Cypher returns labels as a list of strings and properties as a map of strings to values.
            @SuppressWarnings("unchecked") List<String> labels = CypherRows.required(row, "labels", List.class, itemContext);
            // Cypher returns labels as a list of strings and properties as a map of strings to values.
            @SuppressWarnings("unchecked") Map<String, Object> props = CypherRows.required(row, PROPS, Map.class, itemContext);
            nodeMap.put(id, instantiateItemNode(id, labels, props));
        }

        // 2) Roots of the model.
        Collection<Map<String, Object>> rootRows = neo4jClient.query(
                "MATCH (m:CodeModel {modelId: $modelId})-[:CONTAINS_CODE_ROOT]->(root:CodeItem) RETURN root.ardocoId AS rootId")
                .bind(modelId)
                .to(MODEL_ID)
                .fetch()
                .all();

        CodeModelNode modelNode = new CodeModelNode(modelId, metamodel.name());
        for (Map<String, Object> row : rootRows) {
            CodeItemNode root = nodeMap.get(row.get("rootId"));
            if (root != null) {
                modelNode.addContent(root);
            }
        }
        // Register the full item set so CodeModelMapper#toDomain can restore items that are not reachable from a root via the containment hierarchy.
        for (CodeItemNode itemNode : nodeMap.values()) {
            modelNode.addRepositoryItem(itemNode);
        }

        return Optional.of(mapper.toDomain(modelNode, loadCodeFiles(modelId)));
    }

    /**
     * Loads the code files of a code model in the order of their {@code HAS_CODE_FILE} index. Each file is rebuilt from its node properties through
     * the project's Jackson mapping, the same way a code model file is read, so it keeps its original id; {@code CodeFile} has no constructor that
     * takes an id.
     */
    private List<CodeFile> loadCodeFiles(String modelId) {
        Collection<Map<String, Object>> rows = neo4jClient.query("""
                MATCH (m:CodeModel {modelId: $modelId})-[r:HAS_CODE_FILE]->(f:CodeFile)
                RETURN properties(f) AS props
                ORDER BY r.index
                """).bind(modelId).to(MODEL_ID).fetch().all();
        List<CodeFile> codeFiles = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            // Cypher returns labels as a list of strings and properties as a map of strings to values.
            @SuppressWarnings("unchecked") Map<String, Object> props = CypherRows.required(row, PROPS, Map.class, "code file of model " + modelId);
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("id", props.get(ARDOCO_ID));
            json.put("name", props.get("name"));
            json.put(PATH_ELEMENTS, props.get(PATH_ELEMENTS));
            json.put(EXTENSION, props.get(EXTENSION));
            json.put(COMPILATION_UNIT_ID, props.get(COMPILATION_UNIT_ID));
            codeFiles.add(OBJECT_MAPPER.convertValue(json, CodeFile.class));
        }
        return codeFiles;
    }

    /**
     * Reconstructs a concrete {@link CodeItemNode} subtype from its stored Neo4j labels and properties. The most specific label wins so that, e.g., a
     * {@code ClassUnit} (which also carries the {@code Datatype} and {@code CodeItem} labels) is instantiated as a {@link ClassUnitNode}.
     */
    private CodeItemNode instantiateItemNode(String id, List<String> labels, Map<String, Object> props) {
        String context = "properties of code item " + id;
        String name = CypherRows.required(props, "name", String.class, context);
        CodeItemNode node;
        if (labels.contains("CodePackage")) {
            node = new CodePackageNode(name, id);
        } else if (labels.contains("CodeCompilationUnit")) {
            node = new CodeCompilationUnitNode(name, id, CypherRows.required(props, EXTENSION, String.class, context), CypherRows.required(props, LANGUAGE,
                    String.class, context), toStringList(props.get(PATH_ELEMENTS)));
        } else if (labels.contains("CodeAssembly")) {
            node = new CodeAssemblyNode(name, id, (String) props.get(LANGUAGE));
        } else if (labels.contains("ClassUnit")) {
            node = new ClassUnitNode(name, id);
        } else if (labels.contains("InterfaceUnit")) {
            node = new InterfaceUnitNode(name, id);
        } else if (labels.contains("ControlElement")) {
            node = new ControlElementNode(name, id);
        } else if (labels.contains("CodeModule")) {
            node = new CodeModuleNode(name, id);
        } else {
            throw new IllegalStateException("Unknown code item labels for node " + id + ": " + labels);
        }

        // Restore the explicitly persisted parent id and verbatim content order (see CodeItemNode#getParentModuleId() / #getContentIds()).
        node.setComment((String) props.get("comment"));
        node.setParentModuleId((String) props.get("parentModuleId"));
        node.setContentIds(toStringList(props.get("contentIds")));
        if (node instanceof DatatypeNode datatypeNode) {
            datatypeNode.setCompilationUnitId((String) props.get(COMPILATION_UNIT_ID));
            datatypeNode.setParentDatatypeId((String) props.get("parentDatatypeId"));
            datatypeNode.setExtendedDataTypesIds(toStringList(props.get("extendedDataTypesIds")));
            datatypeNode.setImplementedDataTypesIds(toStringList(props.get("implementedDataTypesIds")));
            datatypeNode.setDatatypeReferencesIds(toStringList(props.get("datatypeReferencesIds")));
        }
        return node;
    }

    private static List<String> toStringList(@Nullable Object value) {
        List<String> result = new ArrayList<>();
        if (value == null) {
            return result;
        }
        if (value instanceof List<?> list) {
            for (Object element : list) {
                result.add(element == null ? null : element.toString());
            }
            return result;
        }
        // Neo4j sometimes surfaces single-element collections as a bare value, or arrays as Object[].
        if (value instanceof Object[] array) {
            for (Object element : array) {
                result.add(element == null ? null : element.toString());
            }
            return result;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object element : iterable) {
                result.add(element == null ? null : element.toString());
            }
            return result;
        }
        result.add(value.toString());
        return result;
    }

    /**
     * Saves the given code model. This method first deletes every stored code model of the same metamodel and any stored model with the same ID,
     * each with its items, code files and their inconsistencies, so that stale data is not retained. A second model of the same metamodel thus
     * replaces the first one, as it does in memory mode, where the model states keep one model per metamodel.
     * <p>
     * Deliberately does not use {@code repository.save(CodeModelNode)}: a plain Spring Data cascade walks the whole cyclic
     * {@code CodeItemNode} object graph with its own per-node id resolution (the code model is the single largest contributor to base-persistence
     * time - TeaStore: tens of seconds for ~3,800 items). {@link CodeModelMapper#toNode} already builds the complete, de-duplicated node graph (one
     * {@link CodeItemNode} per domain item, cached by id); this method only replaces the final persistence step with targeted, batched Cypher
     * ({@code UNWIND}/{@code CREATE}), grouped by concrete item type since Cypher cannot parameterize a node label without APOC.
     *
     * @param model The domain CodeModel object to be saved into the database.
     */
    @Transactional
    public void saveCodeModel(CodeModel model) {
        repository.deleteByMetamodel(model.getMetamodel().name());
        repository.deleteByModelId(model.getId());
        CodeModelNode modelNode = mapper.toNode(model);
        persistCodeModelBatched(modelNode, model.getCodeFiles());
    }

    private static final int BATCH_CHUNK_SIZE = 2000;

    private void persistCodeModelBatched(CodeModelNode modelNode, List<CodeFile> codeFiles) {
        neo4jClient.query("CREATE (m:CodeModel {id: $id, modelId: $modelId, metamodel: $metamodel})")
                .bind(UUID.randomUUID().toString())
                .to("id")
                .bind(modelNode.getModelId())
                .to(MODEL_ID)
                .bind(modelNode.getMetamodel())
                .to("metamodel")
                .run();

        Collection<CodeItemNode> items = modelNode.getAllRepositoryItems();
        createCodeItemNodes(items);
        LinkTargetErrors errors = new LinkTargetErrors("CodeModel " + modelNode.getModelId());
        createContainsCodeItemEdges(items, errors);
        createModelToItemEdges("HAS_REPOSITORY_ITEM", modelNode.getModelId(), items.stream().map(CodeItemNode::getArdocoId).toList(), errors);
        createModelToItemEdges("CONTAINS_CODE_ROOT", modelNode.getModelId(), modelNode.getContent().stream().map(CodeItemNode::getArdocoId).toList(), errors);
        createDatatypeReferenceEdges(items, errors);
        createCodeFiles(modelNode.getModelId(), codeFiles, errors);
        errors.throwIfAny(logger);
    }

    /**
     * Stores the code files of a code model as {@code CodeFile:Traceable} nodes, merged by {@code ardocoId}, with the properties {@code ardocoId},
     * {@code name}, {@code pathElements}, {@code extension} and, only when the file has one, {@code compilationUnitId}. Each file gets a
     * {@code HAS_CODE_FILE} relationship from the {@code CodeModel} node whose {@code index} property is the file's position in the model's list, and a
     * {@code FILE_OF} relationship to its {@code CodeCompilationUnit} when the file has a compilation unit id. A compilation unit id that does not match
     * exactly one code item is collected in {@code errors}, like the other code-model relationships. Code files are not code items: they do not carry
     * the {@code CodeItem} label and are not in {@code HAS_REPOSITORY_ITEM}.
     */
    private void createCodeFiles(String modelId, List<CodeFile> codeFiles, LinkTargetErrors errors) {
        if (codeFiles.isEmpty()) {
            return;
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        List<Map<String, Object>> fileOfEdges = new ArrayList<>();
        for (int index = 0; index < codeFiles.size(); index++) {
            CodeFile codeFile = codeFiles.get(index);
            Map<String, Object> props = new LinkedHashMap<>();
            props.put(ARDOCO_ID, codeFile.getId());
            putIfNotNull(props, "name", codeFile.getName());
            props.put(PATH_ELEMENTS, codeFile.getPathElements());
            props.put(EXTENSION, codeFile.getExtension());
            codeFile.getCompilationUnitId().ifPresent(compilationUnitId -> {
                props.put(COMPILATION_UNIT_ID, compilationUnitId);
                fileOfEdges.add(Map.of(SOURCE_ID, codeFile.getId(), TARGET_ID, compilationUnitId));
            });
            rows.add(Map.of("index", (long) index, PROPS, props));
        }
        for (List<Map<String, Object>> chunk : chunk(rows, BATCH_CHUNK_SIZE)) {
            neo4jClient.query("""
                    MATCH (m:CodeModel {modelId: $modelId})
                    UNWIND $rows AS row
                    MERGE (f:CodeFile:Traceable {ardocoId: row.props.ardocoId})
                    SET f = row.props
                    CREATE (m)-[:HAS_CODE_FILE {index: row.index}]->(f)
                    """).bind(modelId).to(MODEL_ID).bind(chunk).to("rows").run();
        }
        for (List<Map<String, Object>> chunk : chunk(fileOfEdges, BATCH_CHUNK_SIZE)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query("""
                    UNWIND range(0, size($edges) - 1) AS index
                    WITH index, $edges[index] AS edge
                    OPTIONAL MATCH (s:CodeFile:Traceable {ardocoId: edge.sourceId}) USING INDEX SEEK s:Traceable(ardocoId)
                    WITH index, edge, collect(s) AS sources
                    OPTIONAL MATCH (t:CodeCompilationUnit:CodeItem:Traceable {ardocoId: edge.targetId}) USING INDEX SEEK t:Traceable(ardocoId)
                    WITH index, edge, sources, collect(t) AS targets
                    FOREACH (s IN CASE WHEN size(sources) = 1 AND size(targets) = 1 THEN sources ELSE [] END |
                        FOREACH (t IN targets | CREATE (s)-[:FILE_OF]->(t)))
                    WITH edge, size(sources) AS sourceMatches, size(targets) AS targetMatches
                    WHERE sourceMatches <> 1 OR targetMatches <> 1
                    RETURN edge.sourceId AS sourceId, edge.targetId AS targetId, sourceMatches, targetMatches
                    """).bind(chunk).to("edges").fetch().all());
            errors.recordEdges("FILE_OF", unresolved);
        }
    }

    /**
     * Groups {@code items} by concrete node type (Cypher cannot parameterize a label without APOC) and creates each group in one batched,
     * chunked {@code UNWIND}/{@code CREATE} per type. Every concrete {@link CodeItemNode} subtype is handled, even ones with zero instances in a
     * given model, so the full label/property shape is always available.
     */
    private void createCodeItemNodes(Collection<CodeItemNode> items) {
        Map<String, Map<String, Object>> codePackages = new LinkedHashMap<>();
        Map<String, Map<String, Object>> codeModules = new LinkedHashMap<>();
        Map<String, Map<String, Object>> codeAssemblies = new LinkedHashMap<>();
        Map<String, Map<String, Object>> controlElements = new LinkedHashMap<>();
        Map<String, Map<String, Object>> compilationUnits = new LinkedHashMap<>();
        Map<String, Map<String, Object>> classUnits = new LinkedHashMap<>();
        Map<String, Map<String, Object>> interfaceUnits = new LinkedHashMap<>();

        for (CodeItemNode node : items) {
            Map<String, Object> props = baseItemProps(node);
            if (node instanceof CodeCompilationUnitNode c) {
                putIfNotNull(props, EXTENSION, c.getExtension());
                putIfNotNull(props, LANGUAGE, c.getLanguage());
                putIfNotNull(props, PATH_ELEMENTS, c.getPathElements());
                compilationUnits.put(node.getArdocoId(), props);
            } else if (node instanceof CodeAssemblyNode c) {
                putIfNotNull(props, LANGUAGE, c.getLanguage());
                codeAssemblies.put(node.getArdocoId(), props);
            } else if (node instanceof ClassUnitNode c) {
                addDatatypeProps(props, c);
                classUnits.put(node.getArdocoId(), props);
            } else if (node instanceof InterfaceUnitNode c) {
                addDatatypeProps(props, c);
                interfaceUnits.put(node.getArdocoId(), props);
            } else if (node instanceof CodeModuleNode) {
                codeModules.put(node.getArdocoId(), props);
            } else if (node instanceof CodePackageNode) {
                codePackages.put(node.getArdocoId(), props);
            } else if (node instanceof ControlElementNode) {
                controlElements.put(node.getArdocoId(), props);
            } else {
                throw new IllegalStateException("Unknown CodeItemNode subtype: " + node.getClass().getName());
            }
        }

        createNodesByLabel("CodePackage:CodeItem:Traceable", codePackages.values());
        createNodesByLabel("CodeModule:CodeItem:Traceable", codeModules.values());
        createNodesByLabel("CodeAssembly:CodeModule:CodeItem:Traceable", codeAssemblies.values());
        createNodesByLabel("ControlElement:CodeItem:Traceable", controlElements.values());
        createNodesByLabel("CodeCompilationUnit:CodeItem:Traceable", compilationUnits.values());
        createNodesByLabel("ClassUnit:Datatype:CodeItem:Traceable", classUnits.values());
        createNodesByLabel("InterfaceUnit:Datatype:CodeItem:Traceable", interfaceUnits.values());
    }

    private Map<String, Object> baseItemProps(CodeItemNode node) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put(ARDOCO_ID, node.getArdocoId());
        putIfNotNull(props, "name", node.getName());
        putIfNotNull(props, "comment", node.getComment());
        putIfNotNull(props, "parentModuleId", node.getParentModuleId());
        putIfNotNull(props, "contentIds", node.getContentIds());
        return props;
    }

    private void addDatatypeProps(Map<String, Object> props, DatatypeNode node) {
        putIfNotNull(props, COMPILATION_UNIT_ID, node.getCompilationUnitId());
        putIfNotNull(props, "parentDatatypeId", node.getParentDatatypeId());
        putIfNotNull(props, "extendedDataTypesIds", node.getExtendedDataTypesIds());
        putIfNotNull(props, "implementedDataTypesIds", node.getImplementedDataTypesIds());
        putIfNotNull(props, "datatypeReferencesIds", node.getDatatypeReferencesIds());
    }

    private static void putIfNotNull(Map<String, Object> map, String key, @Nullable Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    private void createNodesByLabel(String labels, Collection<Map<String, Object>> items) {
        if (items.isEmpty()) {
            return;
        }
        for (List<Map<String, Object>> chunk : chunk(new ArrayList<>(items), BATCH_CHUNK_SIZE)) {
            neo4jClient.query("""
                    UNWIND $items AS item
                    CREATE (n:%s)
                    SET n += item
                    """.formatted(labels)).bind(chunk).to("items").run();
        }
    }

    /** {@code CONTAINS_CODE_ITEM}: only for children actually resolvable in the model (mirrors the in-memory node graph, not the raw {@code contentIds}). */
    private void createContainsCodeItemEdges(Collection<CodeItemNode> items, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (CodeItemNode parent : items) {
            for (CodeItemNode child : parent.getContent()) {
                edges.add(Map.of(SOURCE_ID, parent.getArdocoId(), TARGET_ID, child.getArdocoId()));
            }
        }
        createTraceableToTraceableEdges("CONTAINS_CODE_ITEM", edges, errors);
    }

    private void createModelToItemEdges(String relationshipType, String modelId, List<String> itemIds, LinkTargetErrors errors) {
        if (itemIds.isEmpty()) {
            return;
        }
        for (List<String> idChunk : chunk(itemIds, BATCH_CHUNK_SIZE)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query("""
                    MATCH (m:CodeModel {modelId: $modelId})
                    UNWIND range(0, size($itemIds) - 1) AS index
                    WITH m, index, $itemIds[index] AS itemId
                    OPTIONAL MATCH (n:CodeItem:Traceable {ardocoId: itemId}) USING INDEX SEEK n:Traceable(ardocoId)
                    WITH m, index, itemId, collect(n) AS targets
                    FOREACH (target IN CASE WHEN size(targets) = 1 THEN targets ELSE [] END | CREATE (m)-[:%s]->(target))
                    WITH itemId, size(targets) AS targetMatches
                    WHERE targetMatches <> 1
                    RETURN $modelId AS sourceId, itemId AS targetId, 1 AS sourceMatches, targetMatches
                    """.formatted(relationshipType)).bind(modelId).to(MODEL_ID).bind(idChunk).to("itemIds").fetch().all());
            errors.recordEdges(relationshipType, unresolved);
        }
    }

    /** {@code EXTENDS}/{@code IMPLEMENTS}/{@code REFERENCES_DATATYPE}, from the verbatim id-list properties (not the {@code Set<DatatypeNode>} fields). */
    private void createDatatypeReferenceEdges(Collection<CodeItemNode> items, LinkTargetErrors errors) {
        List<Map<String, Object>> extendsEdges = new ArrayList<>();
        List<Map<String, Object>> implementsEdges = new ArrayList<>();
        List<Map<String, Object>> referencesEdges = new ArrayList<>();
        for (CodeItemNode node : items) {
            if (!(node instanceof DatatypeNode dt)) {
                continue;
            }
            addEdges(extendsEdges, dt.getArdocoId(), dt.getExtendedDataTypesIds());
            addEdges(implementsEdges, dt.getArdocoId(), dt.getImplementedDataTypesIds());
            addEdges(referencesEdges, dt.getArdocoId(), dt.getDatatypeReferencesIds());
        }
        createTraceableToTraceableEdges("EXTENDS", extendsEdges, errors);
        createTraceableToTraceableEdges("IMPLEMENTS", implementsEdges, errors);
        createTraceableToTraceableEdges("REFERENCES_DATATYPE", referencesEdges, errors);
    }

    private static void addEdges(List<Map<String, Object>> edges, String sourceId, @Nullable List<String> targetIds) {
        if (targetIds == null) {
            return;
        }
        for (String targetId : targetIds) {
            edges.add(Map.of(SOURCE_ID, sourceId, TARGET_ID, targetId));
        }
    }

    private void createTraceableToTraceableEdges(String relationshipType, List<Map<String, Object>> edges, LinkTargetErrors errors) {
        if (edges.isEmpty()) {
            return;
        }
        for (List<Map<String, Object>> chunk : chunk(edges, BATCH_CHUNK_SIZE)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query("""
                    UNWIND range(0, size($edges) - 1) AS index
                    WITH index, $edges[index] AS edge
                    OPTIONAL MATCH (s:CodeItem:Traceable {ardocoId: edge.sourceId}) USING INDEX SEEK s:Traceable(ardocoId)
                    WITH index, edge, collect(s) AS sources
                    OPTIONAL MATCH (t:CodeItem:Traceable {ardocoId: edge.targetId}) USING INDEX SEEK t:Traceable(ardocoId)
                    WITH index, edge, sources, collect(t) AS targets
                    FOREACH (s IN CASE WHEN size(sources) = 1 AND size(targets) = 1 THEN sources ELSE [] END |
                        FOREACH (t IN targets | CREATE (s)-[:%s]->(t)))
                    WITH edge, size(sources) AS sourceMatches, size(targets) AS targetMatches
                    WHERE sourceMatches <> 1 OR targetMatches <> 1
                    RETURN edge.sourceId AS sourceId, edge.targetId AS targetId, sourceMatches, targetMatches
                    """.formatted(relationshipType)).bind(chunk).to("edges").fetch().all());
            errors.recordEdges(relationshipType, unresolved);
        }
    }

    private static <T> List<List<T>> chunk(List<T> items, int size) {
        List<List<T>> chunks = new ArrayList<>();
        for (int i = 0; i < items.size(); i += size) {
            chunks.add(items.subList(i, Math.min(i + size, items.size())));
        }
        return chunks;
    }

}
