/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModelWithComponentsAndInterfaces;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureInterface;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureMethod;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ModelJson;

/**
 * Stores every field of the code items and the content order of both kinds of model. The code models are read from JSON with ArDoCo's own mapper, the
 * same way a code model file is read, so each field can be given explicitly: line numbers, callee names and imported module names with values, as an
 * empty list and missing, and a model content list that is neither sorted nor free of items whose parent is also listed.
 */
@Deterministic
@SpringBootTest(classes = Neo4jPersistenceContext.class)
class CodeItemFieldsPersistenceTest extends AbstractNeo4jTest {

    private static final Metamodel CODE_METAMODEL = Metamodel.CODE_WITH_COMPILATION_UNITS;
    private static final String CODE_ITEM_REPOSITORY = "codeItemRepository";

    /**
     * A package with three compilation units (imports given, empty and missing), a class and an interface with line numbers (one end line unknown), three
     * methods (callees given, empty and missing, the last without line numbers) and an assembly with imports. The model content lists the package, a
     * compilation unit inside that package and the assembly, in this order.
     */
    private static final String CODE_MODEL_JSON = """
            {"id": "t1_model", "codeItemRepository": {"repository": {
              "t1_pkg": {"type": "CodePackage", "id": "t1_pkg", "name": "shop", "comment": null, "parentId": null,
                         "content": ["t1_cu1", "t1_cu2", "t1_cu3"]},
              "t1_cu1": {"type": "CodeCompilationUnit", "id": "t1_cu1", "name": "Cart", "comment": "the cart", "parentId": "t1_pkg",
                         "content": ["t1_cls", "t1_ifc"], "pathElements": ["src", "shop"], "extension": "java", "language": "JAVA",
                         "importedModuleNames": ["java.util.List", "java.util.Map"]},
              "t1_cu2": {"type": "CodeCompilationUnit", "id": "t1_cu2", "name": "Empty", "comment": null, "parentId": "t1_pkg", "content": [],
                         "pathElements": ["src", "shop"], "extension": "java", "language": "JAVA", "importedModuleNames": []},
              "t1_cu3": {"type": "CodeCompilationUnit", "id": "t1_cu3", "name": "Old", "comment": null, "parentId": "t1_pkg", "content": [],
                         "pathElements": ["src", "shop"], "extension": "java", "language": "JAVA"},
              "t1_cls": {"type": "ClassUnit", "id": "t1_cls", "name": "Cart", "comment": null, "compilationUnitId": "t1_cu1", "parentDatatypeId": null,
                         "startLine": 3, "endLine": 40, "extendedDataTypesIds": [], "implementedDataTypesIds": ["t1_ifc"], "datatypeReferencesIds": [],
                         "content": ["t1_m1", "t1_m2", "t1_m3"]},
              "t1_ifc": {"type": "InterfaceUnit", "id": "t1_ifc", "name": "Priced", "comment": null, "compilationUnitId": "t1_cu1",
                         "parentDatatypeId": null, "startLine": 42, "endLine": -1, "extendedDataTypesIds": [], "implementedDataTypesIds": [],
                         "datatypeReferencesIds": [], "content": []},
              "t1_m1": {"type": "ControlElement", "id": "t1_m1", "name": "add", "comment": null, "startLine": 5, "endLine": 9,
                        "calleeNames": ["validate", "toString"]},
              "t1_m2": {"type": "ControlElement", "id": "t1_m2", "name": "clear", "comment": null, "startLine": 11, "endLine": 12, "calleeNames": []},
              "t1_m3": {"type": "ControlElement", "id": "t1_m3", "name": "legacy", "comment": null},
              "t1_asm": {"type": "CodeAssembly", "id": "t1_asm", "name": "native", "comment": null, "parentId": null, "content": [],
                         "language": "CPP", "importedModuleNames": ["stdio.h"]}
            }}, "content": ["t1_pkg", "t1_cu1", "t1_asm"], "codeFiles": []}
            """;

    /** One item of each code item type that has no more specific type: a plain module, a computational object and a datatype. */
    private static final String PLAIN_TYPES_JSON = """
            {"id": "t4_model", "codeItemRepository": {"repository": {
              "t4_mod": {"type": "CodeModule", "id": "t4_mod", "name": "module", "comment": null, "parentId": null, "content": ["t4_co", "t4_dt"]},
              "t4_co": {"type": "ComputationalObject", "id": "t4_co", "name": "object", "comment": "computes"},
              "t4_dt": {"type": "Datatype", "id": "t4_dt", "name": "datatype", "comment": null, "compilationUnitId": null, "parentDatatypeId": null,
                        "startLine": 1, "endLine": 2, "extendedDataTypesIds": [], "implementedDataTypesIds": [], "datatypeReferencesIds": [],
                        "content": []}
            }}, "content": ["t4_mod"], "codeFiles": []}
            """;

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Autowired
    private Neo4jClient neo4jClient;

    @BeforeEach
    void clearDatabase() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("Line numbers, callee names and imported module names are node properties; an empty list stays empty and a missing list stays missing")
    void codeItemFieldsAreNodeProperties() {
        persistenceHandler.saveModel(CODE_METAMODEL, readCodeModel(CODE_MODEL_JSON));

        Map<String, Object> method = properties("t1_m1");
        Assertions.assertEquals(5L, method.get("startLine"));
        Assertions.assertEquals(9L, method.get("endLine"));
        Assertions.assertEquals(List.of("validate", "toString"), method.get("calleeNames"));
        Assertions.assertEquals(List.of(), properties("t1_m2").get("calleeNames"));
        Map<String, Object> legacy = properties("t1_m3");
        Assertions.assertEquals(-1L, legacy.get("startLine"));
        Assertions.assertEquals(-1L, legacy.get("endLine"));
        Assertions.assertFalse(legacy.containsKey("calleeNames"), legacy.toString());

        Assertions.assertEquals(3L, properties("t1_cls").get("startLine"));
        Assertions.assertEquals(40L, properties("t1_cls").get("endLine"));
        Assertions.assertEquals(42L, properties("t1_ifc").get("startLine"));
        Assertions.assertEquals(-1L, properties("t1_ifc").get("endLine"));

        Assertions.assertEquals(List.of("java.util.List", "java.util.Map"), properties("t1_cu1").get("importedModuleNames"));
        Assertions.assertEquals(List.of(), properties("t1_cu2").get("importedModuleNames"));
        Assertions.assertFalse(properties("t1_cu3").containsKey("importedModuleNames"));
        Assertions.assertEquals(List.of("stdio.h"), properties("t1_asm").get("importedModuleNames"));
    }

    @Test
    @DisplayName("The code items read back are equal to the original ones, field by field and by the equals method of the code item classes")
    void codeItemsRoundTrip() {
        CodeModel original = readCodeModel(CODE_MODEL_JSON);
        persistenceHandler.saveModel(CODE_METAMODEL, original);

        CodeModel loaded = (CodeModel) persistenceHandler.loadModel(CODE_METAMODEL);

        Assertions.assertNotNull(loaded);
        Assertions.assertEquals(ModelJson.codeModelTree(original).get(CODE_ITEM_REPOSITORY), ModelJson.codeModelTree(loaded).get(CODE_ITEM_REPOSITORY));
        Assertions.assertEquals(original.createCodeModelDto().codeItemRepository().getRepository(), loaded.createCodeModelDto()
                .codeItemRepository()
                .getRepository());
    }

    @Test
    @DisplayName("The content list of a code model keeps its order and the items whose parent is also listed")
    void codeModelContentKeepsOrder() {
        CodeModel original = readCodeModel(CODE_MODEL_JSON);
        persistenceHandler.saveModel(CODE_METAMODEL, original);

        CodeModel loaded = (CodeModel) persistenceHandler.loadModel(CODE_METAMODEL);

        Assertions.assertNotNull(loaded);
        Assertions.assertEquals(List.of("t1_pkg", "t1_cu1", "t1_asm"), loaded.createCodeModelDto().content());
        Assertions.assertEquals(ModelJson.codeModelTree(original), ModelJson.codeModelTree(loaded));
    }

    @Test
    @DisplayName("A plain code module, computational object and datatype are stored with their own label and read back unchanged")
    void typesWithoutSubtypeRoundTrip() {
        CodeModel original = readCodeModel(PLAIN_TYPES_JSON);
        persistenceHandler.saveModel(CODE_METAMODEL, original);

        Assertions.assertEquals(List.of("CodeItem", "CodeModule", "Traceable"), labels("t4_mod"));
        Assertions.assertEquals(List.of("CodeItem", "ComputationalObject", "Traceable"), labels("t4_co"));
        Assertions.assertEquals(List.of("CodeItem", "Datatype", "Traceable"), labels("t4_dt"));

        CodeModel loaded = (CodeModel) persistenceHandler.loadModel(CODE_METAMODEL);

        Assertions.assertNotNull(loaded);
        Assertions.assertEquals(ModelJson.codeModelTree(original), ModelJson.codeModelTree(loaded));
        Assertions.assertEquals(original.createCodeModelDto().codeItemRepository().getRepository(), loaded.createCodeModelDto()
                .codeItemRepository()
                .getRepository());
    }

    @Test
    @DisplayName("The content list of an architecture model keeps its order, interfaces and components mixed")
    void architectureModelContentKeepsOrder() {
        var dataInterface = new ArchitectureInterface("IDataStore", "t2_iface_data", new TreeSet<>(List.of(new ArchitectureMethod("fetch(Query)"))));
        var authInterface = new ArchitectureInterface("IAuth", "t2_iface_auth", new TreeSet<>(List.of(new ArchitectureMethod("login(User)"))));
        var driver = new ArchitectureComponent("Driver", "t2_comp_driver", new TreeSet<>(), new TreeSet<>(), new TreeSet<>(), "Driver");
        var auth = new ArchitectureComponent("Auth", "t2_comp_auth", new TreeSet<>(), new TreeSet<>(List.of(authInterface)), new TreeSet<>(List.of(
                dataInterface)), "Service");
        var store = new ArchitectureComponent("Store", "t2_comp_store", new TreeSet<>(List.of(driver)), new TreeSet<>(List.of(dataInterface)), new TreeSet<>(),
                "Component");
        List<ArchitectureItem> content = new ArrayList<>(List.of(dataInterface, store, authInterface, auth, driver));
        ArchitectureModel original = new ArchitectureModelWithComponentsAndInterfaces("t2_model", content);
        Metamodel metamodel = Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES;
        persistenceHandler.saveModel(metamodel, original);

        ArchitectureModel loaded = (ArchitectureModel) persistenceHandler.loadModel(metamodel);

        Assertions.assertNotNull(loaded);
        Assertions.assertEquals(List.of("t2_iface_data", "t2_comp_store", "t2_iface_auth", "t2_comp_auth", "t2_comp_driver"), loaded.getContent()
                .stream()
                .map(ArchitectureItem::getId)
                .toList());
        Assertions.assertEquals(ModelJson.architectureModelTree(original), ModelJson.architectureModelTree(loaded));
        Assertions.assertEquals(original, loaded);
    }

    private static CodeModel readCodeModel(String json) {
        return new CodeModelWithCompilationUnits(JsonHandling.createObjectMapper().readValue(json, CodeModel.CodeModelDto.class));
    }

    private Map<String, Object> properties(String id) {
        return neo4jClient.query("MATCH (n:CodeItem {ardocoId: $id}) RETURN properties(n) AS p")
                .bind(id)
                .to("id")
                .fetchAs(Map.class)
                .mappedBy((typeSystem, neo4jRecord) -> neo4jRecord.get("p").asMap())
                .one()
                .orElseThrow();
    }

    private List<String> labels(String id) {
        return neo4jClient.query("MATCH (n:CodeItem {ardocoId: $id}) UNWIND labels(n) AS label WITH label ORDER BY label RETURN collect(label) AS l")
                .bind(id)
                .to("id")
                .fetchAs(List.class)
                .mappedBy((typeSystem, neo4jRecord) -> neo4jRecord.get("l").asList(value -> value.asString()))
                .one()
                .orElseThrow();
    }
}
