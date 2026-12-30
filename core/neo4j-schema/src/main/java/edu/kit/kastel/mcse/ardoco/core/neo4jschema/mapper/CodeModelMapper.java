/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper;

import java.util.*;
import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnitsAndPackages;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.*;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Converts a code model of ArDoCo into its graph nodes (the model node with its code items) for saving, and graph nodes back into a code model or code
 * items when loading, optionally together with the model's code files.
 */
@Deterministic
@Component
public class CodeModelMapper {

    /**
     * One node factory per code item class, in a fixed order, so that the lookup in {@code createNode} checks the classes in the same order in every run.
     */
    private static final SequencedMap<Class<? extends CodeItem>, BiFunction<CodeItem, String, CodeItemNode>> NODE_FACTORIES = nodeFactories();

    private static SequencedMap<Class<? extends CodeItem>, BiFunction<CodeItem, String, CodeItemNode>> nodeFactories() {
        LinkedHashMap<Class<? extends CodeItem>, BiFunction<CodeItem, String, CodeItemNode>> factories = new LinkedHashMap<>();
        factories.put(CodePackage.class, (item, id) -> new CodePackageNode(item.getName(), id));
        factories.put(CodeCompilationUnit.class, (item, id) -> {
            var c = (CodeCompilationUnit) item;
            return new CodeCompilationUnitNode(c.getName(), id, c.getExtension(), c.getLanguage().name(), c.getPathElements());
        });
        factories.put(ClassUnit.class, (item, id) -> new ClassUnitNode(item.getName(), id));
        factories.put(InterfaceUnit.class, (item, id) -> new InterfaceUnitNode(item.getName(), id));
        factories.put(CodeAssembly.class, (item, id) -> new CodeAssemblyNode(item.getName(), id, ((CodeAssembly) item).getLanguage()));
        factories.put(ControlElement.class, (item, id) -> new ControlElementNode(item.getName(), id));
        // The plain types come after their subtypes, so that only an item of exactly this type gets the plain node.
        factories.put(CodeModule.class, (item, id) -> new CodeModuleNode(item.getName(), id));
        factories.put(Datatype.class, (item, id) -> new DatatypeNode(item.getName(), id));
        factories.put(ComputationalObject.class, (item, id) -> new ComputationalObjectNode(item.getName(), id));
        return Collections.unmodifiableSequencedMap(factories);
    }

    /**
     * The type name of each node class in a code model file, subtypes before their base types, so that the first matching class names the node.
     */
    private static final SequencedMap<Class<? extends CodeItemNode>, String> TYPE_NAMES = typeNames();

    private static SequencedMap<Class<? extends CodeItemNode>, String> typeNames() {
        LinkedHashMap<Class<? extends CodeItemNode>, String> names = new LinkedHashMap<>();
        names.put(CodePackageNode.class, "CodePackage");
        names.put(CodeCompilationUnitNode.class, "CodeCompilationUnit");
        names.put(CodeAssemblyNode.class, "CodeAssembly");
        names.put(CodeModuleNode.class, "CodeModule");
        names.put(ClassUnitNode.class, "ClassUnit");
        names.put(InterfaceUnitNode.class, "InterfaceUnit");
        names.put(DatatypeNode.class, "Datatype");
        names.put(ControlElementNode.class, "ControlElement");
        names.put(ComputationalObjectNode.class, "ComputationalObject");
        return Collections.unmodifiableSequencedMap(names);
    }

    private static final ObjectMapper OBJECT_MAPPER = JsonHandling.createObjectMapper();
    private static final String START_LINE = "startLine";
    private static final String END_LINE = "endLine";
    private static final String CALLEE_NAMES = "calleeNames";
    private static final String IMPORTED_MODULE_NAMES = "importedModuleNames";
    private static final String CONTENT = "content";

    public CodeModelNode toNode(CodeModel model) {
        CodeModelNode modelNode = new CodeModelNode(model.getId(), model.getMetamodel().name());
        Map<String, CodeItemNode> cache = new LinkedHashMap<>();

        CodeModel.CodeModelDto dto = model.createCodeModelDto();
        CodeItemRepository itemRepo = dto.codeItemRepository();
        Map<String, CodeItem> allItems = itemRepo.getRepository();

        createNodes(allItems, cache);
        wireItems(allItems, cache);
        addRoots(dto.content(), itemRepo, cache, modelNode);
        modelNode.setContentIds(new ArrayList<>(dto.content()));
        linkAllTypeReferences(itemRepo, cache);
        addRepositoryItems(cache, modelNode);

        return modelNode;
    }

    /**
     * Pass 0: Instantiate a node for EVERY item in the repository. The repository - not the containment hierarchy reachable from the model's declared roots -
     * is the authoritative set of items. Relying on getContent() traversal from the roots silently dropped every item whose top-most ancestor was not part of
     * the model's declared content() (observed as ~58% data loss on real code models).
     */
    private void createNodes(Map<String, CodeItem> allItems, Map<String, CodeItemNode> cache) {
        for (CodeItem item : allItems.values()) {
            createNode(item, cache);
        }
    }

    /**
     * Pass 1: Wire the containment hierarchy (CONTAINS_CODE_ITEM) and the explicit parent / compilation-unit / parent-datatype references for every item. The
     * latter are stored verbatim (not derived) because the domain keeps them independent of the content lists (see CodeItemNode#getParentModuleId()).
     */
    private void wireItems(Map<String, CodeItem> allItems, Map<String, CodeItemNode> cache) {
        for (Map.Entry<String, CodeItem> entry : allItems.entrySet()) {
            CodeItem item = entry.getValue();
            CodeItemNode itemNode = Objects.requireNonNull(cache.get(entry.getKey()), () -> "No node was created for code item " + entry.getKey());
            addContentNodes(item, itemNode, cache);
            itemNode.setContentIds(rawContentIdsOf(item));
            itemNode.setComment(item.getComment());
            // The item's own serialization keeps a missing list apart from an empty one; the getters of main's classes return an empty list for both.
            JsonNode json = OBJECT_MAPPER.valueToTree(item);
            if (item instanceof CodeModule) {
                itemNode.setParentModuleId(stringOrNull(json.get("parentId")));
            }
            if (item instanceof Datatype datatype && itemNode instanceof DatatypeNode datatypeNode) {
                copyDatatypeReferences(datatype, datatypeNode);
            }
            copyLinesAndNames(json, itemNode);
        }
    }

    /**
     * Copies the source lines, the callee names and the imported module names of an item into its node. The lists are taken as the item serializes
     * them, so a list that is missing stays missing and an empty list stays empty.
     */
    private static void copyLinesAndNames(JsonNode json, CodeItemNode itemNode) {
        switch (itemNode) {
            case ControlElementNode controlElement -> {
                controlElement.setStartLine(json.path(START_LINE).asInt(-1));
                controlElement.setEndLine(json.path(END_LINE).asInt(-1));
                controlElement.setCalleeNames(stringListOrNull(json.get(CALLEE_NAMES)));
            }
            case CodeCompilationUnitNode compilationUnit -> compilationUnit.setImportedModuleNames(stringListOrNull(json.get(IMPORTED_MODULE_NAMES)));
            case CodeAssemblyNode assembly -> assembly.setImportedModuleNames(stringListOrNull(json.get(IMPORTED_MODULE_NAMES)));
            case DatatypeNode datatype -> {
                datatype.setStartLine(json.path(START_LINE).asInt(-1));
                datatype.setEndLine(json.path(END_LINE).asInt(-1));
            }
            default -> {
                // Packages, plain modules and plain computational objects have no such fields.
            }
        }
    }

    private static @Nullable String stringOrNull(@Nullable JsonNode value) {
        return value == null || value.isNull() ? null : value.asString();
    }

    private static @Nullable List<String> stringListOrNull(@Nullable JsonNode value) {
        if (value == null || value.isNull()) {
            return null;
        }
        List<String> strings = new ArrayList<>();
        for (JsonNode element : value) {
            strings.add(element.asString());
        }
        return strings;
    }

    private static void addContentNodes(CodeItem item, CodeItemNode itemNode, Map<String, CodeItemNode> cache) {
        for (CodeItem child : item.getContent()) {
            CodeItemNode childNode = cache.get(child.getId());
            if (childNode != null) {
                itemNode.addContent(childNode);
            }
        }
    }

    /**
     * Persist the content order verbatim from the raw id list (not from getContent(), which drops unresolvable ids). The CONTAINS_CODE_ITEM relationship is
     * unordered; see CodeItemNode#getContentIds().
     */
    private static @Nullable List<String> rawContentIdsOf(CodeItem item) {
        List<String> rawContentIds = switch (item) {
            case CodeModule module -> module.getRawContentIds();
            case ClassUnit classUnit -> classUnit.getContentIds();
            case InterfaceUnit interfaceUnit -> interfaceUnit.getContentIds();
            default -> null;
        };
        return rawContentIds == null ? null : new ArrayList<>(rawContentIds);
    }

    private static void copyDatatypeReferences(Datatype datatype, DatatypeNode datatypeNode) {
        CodeCompilationUnit compilationUnit = datatype.getCompilationUnit();
        if (compilationUnit != null) {
            datatypeNode.setCompilationUnitId(compilationUnit.getId());
        }
        Datatype parentDatatype = datatype.getParentDatatype();
        if (parentDatatype != null) {
            datatypeNode.setParentDatatypeId(parentDatatype.getId());
        }
        datatypeNode.setExtendedDataTypesIds(datatype.getExtendedDataTypesIds());
        datatypeNode.setImplementedDataTypesIds(datatype.getImplementedDataTypesIds());
        datatypeNode.setDatatypeReferencesIds(datatype.getDatatypeReferencesIds());
    }

    /**
     * Pass 2: Roots (CONTAINS_CODE_ROOT) come from the model's declared content.
     */
    private void addRoots(List<String> modelContent, CodeItemRepository itemRepo, Map<String, CodeItemNode> cache, CodeModelNode modelNode) {
        Set<String> modelContentIds = new LinkedHashSet<>(modelContent);
        for (String id : modelContentIds) {
            CodeItem item = itemRepo.getCodeItem(id);
            if (item != null && isRootInModel(item, modelContentIds)) {
                modelNode.addContent(Objects.requireNonNull(cache.get(id), () -> "No node was created for root code item " + id));
            }
        }
    }

    /**
     * Pass 3: Type references (EXTENDS / IMPLEMENTS / REFERENCES_DATATYPE).
     */
    private void linkAllTypeReferences(CodeItemRepository itemRepo, Map<String, CodeItemNode> cache) {
        cache.forEach((id, node) -> {
            if (node instanceof DatatypeNode dtNode && itemRepo.getCodeItem(id) instanceof Datatype dt) {
                linkTypeReferencesToNode(dt, dtNode, cache);
            }
        });
    }

    /**
     * Pass 4: Attach every item to the model via HAS_REPOSITORY_ITEM so persistence retains the complete repository, independent of hierarchy reachability.
     */
    private static void addRepositoryItems(Map<String, CodeItemNode> cache, CodeModelNode modelNode) {
        for (CodeItemNode node : cache.values()) {
            modelNode.addRepositoryItem(node);
        }
    }

    /**
     * Instantiates (or returns the cached) {@link CodeItemNode} for the given domain item without recursing into its children.
     */
    private CodeItemNode createNode(CodeItem item, Map<String, CodeItemNode> cache) {
        return cache.computeIfAbsent(item.getId(), id -> NODE_FACTORIES.entrySet()
                .stream()
                .filter(e -> e.getKey().isInstance(item))
                .map(e -> e.getValue().apply(item, id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported: " + item.getClass())));
    }

    /**
     * Maps a single CodeItemNode. Useful for restoring specific TraceLink endpoints.
     */
    public CodeItem toDomain(CodeItemNode node) {
        CodeItemRepository localRepo = new CodeItemRepository();
        CodeItem item = instantiateDomainObject(node, localRepo);
        localRepo.init();
        return item;
    }

    /**
     * Maps an entire CodeModel tree without code files.
     */
    public CodeModel toDomain(CodeModelNode node) {
        return toDomain(node, List.of());
    }

    /**
     * Maps an entire CodeModel tree and gives the model the given code files in the given order.
     *
     * @param node      the code model node with its roots and repository items
     * @param codeFiles the code files of the model, in the model's order
     * @return the code model
     */
    public CodeModel toDomain(CodeModelNode node, List<CodeFile> codeFiles) {
        CodeItemRepository repository = new CodeItemRepository();
        Set<CodeItemNode> allNodes = new LinkedHashSet<>();

        // Iterative collection to prevent StackOverflow. Seed from both the roots (CONTAINS_CODE_ROOT) and the full repository set (HAS_REPOSITORY_ITEM) so that
        // items which are not reachable from a root through the containment hierarchy are still restored.
        List<CodeItemNode> seeds = new ArrayList<>(node.getContent());
        seeds.addAll(node.getAllRepositoryItems());
        collectAllNodesIteratively(seeds, allNodes);

        allNodes.forEach(n -> instantiateDomainObject(n, repository));

        repository.init();
        return finalizeCodeModel(node, repository, codeFiles);
    }

    /**
     * Builds the code item of a node the way a code model file is read: the node's properties are put under the names of main's JSON format and read
     * with ArDoCo's own mapper. Main's classes have no constructor that takes an id together with fields such as the source lines, so this keeps every
     * field without changes to them, and a field that was missing in the original stays missing. The item is added to the given repository; the
     * repository registers itself with its items when it is initialized.
     */
    private CodeItem instantiateDomainObject(CodeItemNode node, CodeItemRepository repo) {
        Map<String, @Nullable Object> json = new LinkedHashMap<>();
        json.put("type", typeName(node));
        json.put("id", node.getArdocoId());
        json.put("name", node.getName());
        json.put("comment", node.getComment());
        switch (node) {
            case CodeCompilationUnitNode compilationUnit -> {
                putModuleFields(json, node);
                json.put("pathElements", compilationUnit.getPathElements());
                json.put("extension", compilationUnit.getExtension());
                json.put("language", compilationUnit.getLanguage());
                json.put(IMPORTED_MODULE_NAMES, compilationUnit.getImportedModuleNames());
            }
            case CodeAssemblyNode assembly -> {
                putModuleFields(json, node);
                json.put("language", assembly.getLanguage());
                json.put(IMPORTED_MODULE_NAMES, assembly.getImportedModuleNames());
            }
            case CodePackageNode ignored -> putModuleFields(json, node);
            case CodeModuleNode ignored -> putModuleFields(json, node);
            case DatatypeNode datatype -> {
                json.put("compilationUnitId", datatype.getCompilationUnitId());
                json.put("parentDatatypeId", datatype.getParentDatatypeId());
                json.put(START_LINE, datatype.getStartLine());
                json.put(END_LINE, datatype.getEndLine());
                json.put("extendedDataTypesIds", datatype.getExtendedDataTypesIds());
                json.put("implementedDataTypesIds", datatype.getImplementedDataTypesIds());
                json.put("datatypeReferencesIds", datatype.getDatatypeReferencesIds());
                json.put(CONTENT, node.getContentIds());
            }
            case ControlElementNode controlElement -> {
                json.put(START_LINE, controlElement.getStartLine());
                json.put(END_LINE, controlElement.getEndLine());
                json.put(CALLEE_NAMES, controlElement.getCalleeNames());
            }
            default -> {
                // A plain computational object has no further fields.
            }
        }
        CodeItem item = OBJECT_MAPPER.convertValue(json, CodeItem.class);
        repo.addCodeItem(item);
        return item;
    }

    private static void putModuleFields(Map<String, @Nullable Object> json, CodeItemNode node) {
        json.put("parentId", node.getParentModuleId());
        json.put(CONTENT, node.getContentIds());
    }

    private static String typeName(CodeItemNode node) {
        return TYPE_NAMES.entrySet()
                .stream()
                .filter(entry -> entry.getKey().isInstance(node))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown node type: " + node.getClass().getSimpleName()));
    }

    private void collectAllNodesIteratively(List<CodeItemNode> startNodes, Set<CodeItemNode> visited) {
        Deque<CodeItemNode> stack = new ArrayDeque<>(startNodes);
        while (!stack.isEmpty()) {
            CodeItemNode node = stack.pop();
            if (node == null || !visited.add(node)) {
                continue;
            }

            stack.addAll(node.getContent());
            if (node instanceof DatatypeNode dt) {
                stack.addAll(dt.getExtendedTypes());
                stack.addAll(dt.getImplementedTypes());
                stack.addAll(dt.getReferencedDatatypes());
            }
        }
    }

    private void linkTypeReferencesToNode(Datatype dt, DatatypeNode node, Map<String, CodeItemNode> cache) {
        dt.getExtendedTypes().forEach(t -> node.addExtendedType(datatypeNodeOf(t, cache)));
        dt.getImplementedTypes().forEach(t -> node.addImplementedType(datatypeNodeOf(t, cache)));
        dt.getDatatypeReferences().forEach(t -> node.addReferencedDatatype(datatypeNodeOf(t, cache)));
    }

    private static DatatypeNode datatypeNodeOf(Datatype datatype, Map<String, CodeItemNode> cache) {
        return (DatatypeNode) Objects.requireNonNull(cache.get(datatype.getId()), () -> "No node was created for referenced datatype " + datatype.getId());
    }

    private boolean isRootInModel(CodeItem item, Set<String> modelContent) {
        if (item instanceof CodeModule cm) {
            CodeModule parent = cm.getParent();
            return parent == null || !modelContent.contains(parent.getId());
        }
        if (item instanceof Datatype dt) {
            return (dt.getCompilationUnit() == null || !modelContent.contains(dt.getCompilationUnit().getId())) && (dt
                    .getParentDatatype() == null || !modelContent.contains(dt.getParentDatatype().getId()));
        }
        return true;
    }

    /**
     * Builds the model with its stored content list. A model node without that list gets its roots in sorted order, as the code models of ArDoCo's
     * extractors have them.
     */
    private CodeModel finalizeCodeModel(CodeModelNode node, CodeItemRepository repository, List<CodeFile> codeFiles) {
        List<String> storedContentIds = node.getContentIds();
        List<String> contentIds = new ArrayList<>();
        if (storedContentIds != null) {
            contentIds.addAll(storedContentIds);
        } else {
            SortedSet<CodeItem> roots = new TreeSet<>();
            for (CodeItemNode rootNode : node.getContent()) {
                roots.add(repository.getCodeItem(rootNode.getArdocoId()));
            }
            for (CodeItem root : roots) {
                contentIds.add(root.getId());
            }
        }
        CodeModel.CodeModelDto dto = new CodeModel.CodeModelDto(node.getModelId(), repository, contentIds, new ArrayList<>(codeFiles));
        Metamodel mm = Metamodel.valueOf(node.getMetamodel());
        return (mm == Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES) ?
                new CodeModelWithCompilationUnitsAndPackages(dto) :
                new CodeModelWithCompilationUnits(dto);
    }
}
