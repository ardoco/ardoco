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
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel.*;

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
        return Collections.unmodifiableSequencedMap(factories);
    }

    public CodeModelNode toNode(CodeModel model) {
        CodeModelNode modelNode = new CodeModelNode(model.getId(), model.getMetamodel().name());
        Map<String, CodeItemNode> cache = new LinkedHashMap<>();

        CodeItemRepository itemRepo = model.createCodeModelDto().codeItemRepository();
        Map<String, CodeItem> allItems = itemRepo.getRepository();

        createNodes(allItems, cache);
        wireItems(allItems, cache);
        addRoots(model, itemRepo, cache, modelNode);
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
            if (item instanceof CodeModule module) {
                CodeModule parentModule = module.getParent();
                if (parentModule != null) {
                    itemNode.setParentModuleId(parentModule.getId());
                }
            }
            if (item instanceof Datatype datatype && itemNode instanceof DatatypeNode datatypeNode) {
                copyDatatypeReferences(datatype, datatypeNode);
            }
        }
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
    private void addRoots(CodeModel model, CodeItemRepository itemRepo, Map<String, CodeItemNode> cache, CodeModelNode modelNode) {
        Set<String> modelContentIds = new LinkedHashSet<>(model.createCodeModelDto().content());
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

        // Pass 1: Flat instantiation
        allNodes.forEach(n -> instantiateDomainObject(n, repository));

        // Pass 2: Linking
        for (CodeItemNode itemNode : allNodes) {
            CodeItem currentItem = repository.getCodeItem(itemNode.getArdocoId());
            if (currentItem == null) {
                continue;
            }
            restoreContentIds(currentItem, itemNode.getContentIds());
            if (currentItem instanceof CodeModule module) {
                restoreParentModule(module, itemNode.getParentModuleId(), repository);
            }
            if (itemNode instanceof DatatypeNode dtNode && currentItem instanceof Datatype dtItem) {
                restoreDatatypeLinks(dtItem, dtNode, repository);
            }
        }

        repository.init();
        return finalizeCodeModel(node, repository, codeFiles);
    }

    /**
     * Restores the raw content-id list of a code module, class unit or interface unit; a missing list becomes an empty list. ClassUnit never uses a null
     * content list in the domain (Jackson + constructors always initialize it to []).
     */
    private static void restoreContentIds(CodeItem item, @Nullable List<String> contentIds) {
        if (item instanceof CodeModule module) {
            module.setRawContentIds(copyOrEmpty(contentIds));
        } else if (item instanceof ClassUnit classUnit) {
            classUnit.setRawContentIds(copyOrEmpty(contentIds));
        } else if (item instanceof InterfaceUnit interfaceUnit) {
            interfaceUnit.setRawContentIds(copyOrEmpty(contentIds));
        }
    }

    private static List<String> copyOrEmpty(@Nullable List<String> ids) {
        return ids == null ? new ArrayList<>() : new ArrayList<>(ids);
    }

    /**
     * Explicit parent link (only if it was set in the original model).
     */
    private static void restoreParentModule(CodeModule module, @Nullable String parentModuleId, CodeItemRepository repository) {
        if (parentModuleId != null && repository.getCodeItem(parentModuleId) instanceof CodeModule parentModule) {
            module.setParent(parentModule);
        }
    }

    /**
     * Explicit datatype links + cross-references.
     */
    private static void restoreDatatypeLinks(Datatype dtItem, DatatypeNode dtNode, CodeItemRepository repository) {
        String compilationUnitId = dtNode.getCompilationUnitId();
        if (compilationUnitId != null && repository.getCodeItem(compilationUnitId) instanceof CodeCompilationUnit codeCompilationUnit) {
            dtItem.setCompilationUnit(codeCompilationUnit);
        }
        String parentDatatypeId = dtNode.getParentDatatypeId();
        if (parentDatatypeId != null && repository.getCodeItem(parentDatatypeId) instanceof Datatype parentDt) {
            dtItem.setParentDatatype(parentDt);
        }
        dtItem.setExtendedDataTypesIds(new ArrayList<>(dtNode.getExtendedDataTypesIds()));
        dtItem.setImplementedDataTypesIds(new ArrayList<>(dtNode.getImplementedDataTypesIds()));
        dtItem.setDatatypeReferencesIds(new ArrayList<>(dtNode.getDatatypeReferencesIds()));
    }

    private CodeItem instantiateDomainObject(CodeItemNode node, CodeItemRepository repo) {
        String id = node.getArdocoId();
        CodeItem item = switch (node) {
            case CodePackageNode p -> new CodePackage(id, repo, p.getName());
            case CodeCompilationUnitNode c -> new CodeCompilationUnit(id, repo, c.getName(), new TreeSet<>(), c.getPathElements(), c.getExtension(),
                    ProgrammingLanguage.valueOf(c.getLanguage()));
            case ClassUnitNode c -> new ClassUnit(id, repo, c.getName(), new TreeSet<>());
            case InterfaceUnitNode i -> new InterfaceUnit(id, repo, i.getName(), new TreeSet<>());
            case CodeAssemblyNode a -> new CodeAssembly(id, repo, a.getName(), new TreeSet<>(), Objects.requireNonNull(a.getLanguage(),
                    () -> "CodeAssembly " + id + " has no language; a code assembly can only be restored with its language"));
            case ControlElementNode c -> new ControlElement(id, repo, c.getName());
            default -> throw new IllegalArgumentException("Unknown node type: " + node.getClass().getSimpleName());
        };
        String comment = node.getComment();
        if (comment != null) {
            item.setComment(comment);
        }
        return item;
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

    private CodeModel finalizeCodeModel(CodeModelNode node, CodeItemRepository repository, List<CodeFile> codeFiles) {
        SortedSet<CodeItem> roots = new TreeSet<>();
        for (CodeItemNode rootNode : node.getContent()) {
            roots.add(repository.getCodeItem(rootNode.getArdocoId()));
        }
        List<String> rootIds = new ArrayList<>();
        for (CodeItem root : roots) {
            rootIds.add(root.getId());
        }
        CodeModel.CodeModelDto dto = new CodeModel.CodeModelDto(node.getModelId(), repository, rootIds, new ArrayList<>(codeFiles));
        Metamodel mm = Metamodel.valueOf(node.getMetamodel());
        return (mm == Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES) ?
                new CodeModelWithCompilationUnitsAndPackages(dto) :
                new CodeModelWithCompilationUnits(dto);
    }
}
