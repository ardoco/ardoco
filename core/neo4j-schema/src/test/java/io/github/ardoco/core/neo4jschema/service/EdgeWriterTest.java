/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.service;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModelWithComponentsAndInterfaces;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureInterface;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureMethod;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ClassUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeFile;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.InterfaceUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import io.github.ardoco.core.neo4jschema.CypherBatches;
import io.github.ardoco.core.neo4jschema.mapper.ArchitectureModelMapper;
import io.github.ardoco.core.neo4jschema.mapper.CodeModelMapper;
import io.github.ardoco.core.neo4jschema.repository.architecturemodel.ArchitectureModelRepository;
import io.github.ardoco.core.neo4jschema.repository.codemodel.CodeModelRepository;

/**
 * The architecture and code services write the relationships between their stored nodes with one shared edge writer. The constants below are the
 * Cypher statements the services sent before the writer was shared, copied verbatim. Without a database, a recording {@link Neo4jClient} captures
 * every statement and its parameters; the tests check that the services still send exactly these statements with the same parameters for every label
 * pair, and that {@link EdgeWriter} builds the same text, splits rows into the same chunks and reports the same unresolved rows.
 */
class EdgeWriterTest {

    private static final String ARCHITECTURE_MODEL_TO_ITEM = """
            MATCH (m:ArchitectureModel {modelId: $modelId})
            UNWIND range(0, size($itemIds) - 1) AS index
            WITH m, index, $itemIds[index] AS itemId
            OPTIONAL MATCH (n:ArchitectureItem:Traceable {ardocoId: itemId}) USING INDEX SEEK n:Traceable(ardocoId)
            WITH m, index, itemId, collect(n) AS targets
            FOREACH (target IN CASE WHEN size(targets) = 1 THEN targets ELSE [] END | CREATE (m)-[:%s]->(target))
            WITH itemId, size(targets) AS targetMatches
            WHERE targetMatches <> 1
            RETURN $modelId AS sourceId, itemId AS targetId, 1 AS sourceMatches, targetMatches
            """;

    private static final String ARCHITECTURE_ITEM_TO_ITEM = """
            UNWIND range(0, size($edges) - 1) AS index
            WITH index, $edges[index] AS edge
            OPTIONAL MATCH (s:ArchitectureItem:Traceable {ardocoId: edge.sourceId}) USING INDEX SEEK s:Traceable(ardocoId)
            WITH index, edge, collect(s) AS sources
            OPTIONAL MATCH (t:ArchitectureItem:Traceable {ardocoId: edge.targetId}) USING INDEX SEEK t:Traceable(ardocoId)
            WITH index, edge, sources, collect(t) AS targets
            FOREACH (s IN CASE WHEN size(sources) = 1 AND size(targets) = 1 THEN sources ELSE [] END |
                FOREACH (t IN targets | CREATE (s)-[:%s]->(t)))
            WITH edge, size(sources) AS sourceMatches, size(targets) AS targetMatches
            WHERE sourceMatches <> 1 OR targetMatches <> 1
            RETURN edge.sourceId AS sourceId, edge.targetId AS targetId, sourceMatches, targetMatches
            """;

    private static final String CODE_MODEL_TO_ITEM = """
            MATCH (m:CodeModel {modelId: $modelId})
            UNWIND range(0, size($itemIds) - 1) AS index
            WITH m, index, $itemIds[index] AS itemId
            OPTIONAL MATCH (n:CodeItem:Traceable {ardocoId: itemId}) USING INDEX SEEK n:Traceable(ardocoId)
            WITH m, index, itemId, collect(n) AS targets
            FOREACH (target IN CASE WHEN size(targets) = 1 THEN targets ELSE [] END | CREATE (m)-[:%s]->(target))
            WITH itemId, size(targets) AS targetMatches
            WHERE targetMatches <> 1
            RETURN $modelId AS sourceId, itemId AS targetId, 1 AS sourceMatches, targetMatches
            """;

    private static final String CODE_ITEM_TO_ITEM = """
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
            """;

    private static final String CODE_FILE_TO_COMPILATION_UNIT = """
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
            """;

    @Test
    @DisplayName("The architecture service sends the same relationship statements with the same parameters as before the writer was shared")
    void architectureServiceSendsTheSameEdgeStatements() {
        var login = new ArchitectureMethod("login", "id_m_login");
        var fetch = new ArchitectureMethod("fetch", "id_m_fetch");
        var auth = new ArchitectureInterface("IAuth", "id_i_auth", new TreeSet<>(List.of(login)));
        var data = new ArchitectureInterface("IData", "id_i_data", new TreeSet<>(List.of(fetch)));
        var driver = new ArchitectureComponent("Driver", "id_c_driver", new TreeSet<>(), new TreeSet<>(), new TreeSet<>(), "Driver");
        var service = new ArchitectureComponent("Service", "id_c_service", new TreeSet<>(List.of(driver)), new TreeSet<>(List.of(auth)), new TreeSet<>(List.of(
                data)), "Service");
        var model = new ArchitectureModelWithComponentsAndInterfaces("arch_model", List.of(service, driver, auth, data));
        RecordingClient recorder = new RecordingClient(statement -> List.of());

        new ArchitecturePersistenceService(Mockito.mock(ArchitectureModelRepository.class), new ArchitectureModelMapper(), recorder.client())
                .saveArchitectureModel(model);

        Assertions.assertEquals(List.of(modelToItem(ARCHITECTURE_MODEL_TO_ITEM, "HAS_COMPONENT", "arch_model", "id_c_service", "id_c_driver"), modelToItem(
                ARCHITECTURE_MODEL_TO_ITEM, "HAS_INTERFACE", "arch_model", "id_i_auth", "id_i_data"), itemToItem(ARCHITECTURE_ITEM_TO_ITEM.formatted(
                        "HAS_SUBCOMPONENT"), edge("id_c_service", "id_c_driver")), itemToItem(ARCHITECTURE_ITEM_TO_ITEM.formatted("PROVIDES_INTERFACE"), edge(
                                "id_c_service", "id_i_auth")), itemToItem(ARCHITECTURE_ITEM_TO_ITEM.formatted("REQUIRES_INTERFACE"), edge("id_c_service",
                                        "id_i_data")), itemToItem(ARCHITECTURE_ITEM_TO_ITEM.formatted("HAS_METHOD"), edge("id_i_auth", "id_m_login"), edge(
                                                "id_i_data", "id_m_fetch"))), sentEdges(recorder));
    }

    @Test
    @DisplayName("The code service sends the same relationship statements, including FILE_OF, with the same parameters as before the writer was shared")
    void codeServiceSendsTheSameEdgeStatements() {
        CodeItemRepository repository = new CodeItemRepository();
        CodeCompilationUnit unit = new CodeCompilationUnit("id_cu", repository, "Service", new TreeSet<>(), List.of("src"), "java", ProgrammingLanguage.JAVA);
        InterfaceUnit api = new InterfaceUnit("id_api", repository, "Api", new TreeSet<>());
        ClassUnit base = new ClassUnit("id_base", repository, "Base", new TreeSet<>());
        ClassUnit service = new ClassUnit("id_service", repository, "Service", new TreeSet<>());
        service.setExtendedTypes(new TreeSet<>(List.of(base)));
        service.setImplementedTypes(new TreeSet<>(List.of(api)));
        service.setDatatypeReference(new TreeSet<>(List.of(base)));
        for (var datatype : List.of(api, base, service)) {
            unit.addContent(datatype);
            datatype.setCompilationUnit(unit);
        }
        CodeFile file = new CodeFile("Service", List.of("src"), "java", "id_cu");
        var model = new CodeModelWithCompilationUnits(new CodeModel.CodeModelDto("code_model", repository, List.of("id_cu"), List.of(file)));
        RecordingClient recorder = new RecordingClient(statement -> List.of());

        new CodePersistenceService(Mockito.mock(CodeModelRepository.class), new CodeModelMapper(), recorder.client()).saveCodeModel(model);

        Assertions.assertEquals(List.of(itemToItem(CODE_ITEM_TO_ITEM.formatted("CONTAINS_CODE_ITEM"), edge("id_cu", "id_api"), edge("id_cu", "id_base"), edge(
                "id_cu", "id_service")), modelToItem(CODE_MODEL_TO_ITEM, "HAS_REPOSITORY_ITEM", "code_model", "id_cu", "id_api", "id_base", "id_service"),
                modelToItem(CODE_MODEL_TO_ITEM, "CONTAINS_CODE_ROOT", "code_model", "id_cu"), itemToItem(CODE_ITEM_TO_ITEM.formatted("EXTENDS"), edge(
                        "id_service", "id_base")), itemToItem(CODE_ITEM_TO_ITEM.formatted("IMPLEMENTS"), edge("id_service", "id_api")), itemToItem(
                                CODE_ITEM_TO_ITEM.formatted("REFERENCES_DATATYPE"), edge("id_service", "id_base")), itemToItem(CODE_FILE_TO_COMPILATION_UNIT,
                                        edge(file.getId(), "id_cu"))), sentEdges(recorder));
    }

    @Test
    @DisplayName("The shared writer builds the statement of every label pair and relationship type byte for byte as the services sent it before")
    void writerBuildsTheSameStatementForEveryLabelPair() {
        for (String relationshipType : List.of("HAS_COMPONENT", "HAS_INTERFACE")) {
            Assertions.assertEquals(ARCHITECTURE_MODEL_TO_ITEM.formatted(relationshipType), EdgeWriter.modelToItemStatement("ArchitectureModel",
                    "ArchitectureItem:Traceable", relationshipType));
        }
        for (String relationshipType : List.of("HAS_SUBCOMPONENT", "PROVIDES_INTERFACE", "REQUIRES_INTERFACE", "HAS_METHOD")) {
            Assertions.assertEquals(ARCHITECTURE_ITEM_TO_ITEM.formatted(relationshipType), EdgeWriter.itemToItemStatement("ArchitectureItem:Traceable",
                    "ArchitectureItem:Traceable", relationshipType));
        }
        for (String relationshipType : List.of("HAS_REPOSITORY_ITEM", "CONTAINS_CODE_ROOT")) {
            Assertions.assertEquals(CODE_MODEL_TO_ITEM.formatted(relationshipType), EdgeWriter.modelToItemStatement("CodeModel", "CodeItem:Traceable",
                    relationshipType));
        }
        for (String relationshipType : List.of("CONTAINS_CODE_ITEM", "EXTENDS", "IMPLEMENTS", "REFERENCES_DATATYPE")) {
            Assertions.assertEquals(CODE_ITEM_TO_ITEM.formatted(relationshipType), EdgeWriter.itemToItemStatement("CodeItem:Traceable", "CodeItem:Traceable",
                    relationshipType));
        }
        Assertions.assertEquals(CODE_FILE_TO_COMPILATION_UNIT, EdgeWriter.itemToItemStatement("CodeFile:Traceable", "CodeCompilationUnit:CodeItem:Traceable",
                "FILE_OF"));
    }

    @Test
    @DisplayName("The shared writer sends nothing for no rows and splits more rows than one chunk into statements bound like the services bound them")
    void writerChunksAndBindsLikeTheServices() {
        List<String> itemIds = IntStream.range(0, CypherBatches.CHUNK_SIZE + 1).mapToObj(index -> "id_" + index).toList();
        List<Map<String, Object>> edges = itemIds.stream().map(itemId -> Map.<String, Object>of("sourceId", "id_root", "targetId", itemId)).toList();
        RecordingClient recorder = new RecordingClient(statement -> List.of());
        LinkTargetErrors errors = new LinkTargetErrors("CodeModel code_model");

        EdgeWriter.writeModelToItemEdges(recorder.client(), "CodeModel", "CodeItem:Traceable", "CONTAINS_CODE_ROOT", "code_model", List.of(), errors);
        EdgeWriter.writeItemToItemEdges(recorder.client(), "CodeItem:Traceable", "CodeItem:Traceable", "EXTENDS", List.of(), errors);
        Assertions.assertEquals(List.of(), recorder.statements);

        EdgeWriter.writeModelToItemEdges(recorder.client(), "CodeModel", "CodeItem:Traceable", "HAS_REPOSITORY_ITEM", "code_model", itemIds, errors);
        EdgeWriter.writeItemToItemEdges(recorder.client(), "CodeItem:Traceable", "CodeItem:Traceable", "CONTAINS_CODE_ITEM", edges, errors);

        int chunkSize = CypherBatches.CHUNK_SIZE;
        Assertions.assertEquals(List.of(statement(CODE_MODEL_TO_ITEM.formatted("HAS_REPOSITORY_ITEM"), "modelId", "code_model", "itemIds", itemIds.subList(0,
                chunkSize)), statement(CODE_MODEL_TO_ITEM.formatted("HAS_REPOSITORY_ITEM"), "modelId", "code_model", "itemIds", itemIds.subList(chunkSize,
                        chunkSize + 1)), statement(CODE_ITEM_TO_ITEM.formatted("CONTAINS_CODE_ITEM"), "edges", edges.subList(0, chunkSize)), statement(
                                CODE_ITEM_TO_ITEM.formatted("CONTAINS_CODE_ITEM"), "edges", edges.subList(chunkSize, chunkSize + 1))), recorder.statements);
        Assertions.assertFalse(errors.hasErrors());
    }

    @Test
    @DisplayName("The shared writer records the rows a statement returns as unresolved under the relationship type")
    void writerRecordsUnresolvedRows() {
        RecordingClient recorder = new RecordingClient(statement -> List.of(Map.of("sourceId", "id_i_auth", "targetId", "id_m_missing", "sourceMatches", 1L,
                "targetMatches", 0L)));
        LinkTargetErrors errors = new LinkTargetErrors("ArchitectureModel arch_model");

        EdgeWriter.writeItemToItemEdges(recorder.client(), "ArchitectureItem:Traceable", "ArchitectureItem:Traceable", "HAS_METHOD", List.of(Map.of("sourceId",
                "id_i_auth", "targetId", "id_m_missing")), errors);

        MissingLinkTargetException failure = Assertions.assertThrows(MissingLinkTargetException.class, () -> errors.throwIfAny(LoggerFactory.getLogger(
                EdgeWriterTest.class)));
        Assertions.assertEquals(
                "ArchitectureModel arch_model: 1 link target(s) not resolved - HAS_METHOD: 1 missing, 0 ambiguous; examples: " + "[HAS_METHOD: id_i_auth -> id_m_missing (source found, target missing)]",
                failure.getMessage());
    }

    private static Statement statement(String cypher, Object... namesAndValues) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        for (int index = 0; index < namesAndValues.length; index += 2) {
            parameters.put((String) namesAndValues[index], namesAndValues[index + 1]);
        }
        return new Statement(cypher, parameters);
    }

    private static Sent modelToItem(String template, String relationshipType, String modelId, String... itemIds) {
        return new Sent(template.formatted(relationshipType), List.of("modelId=" + modelId, "itemIds=" + Arrays.stream(itemIds).sorted().toList()));
    }

    private static Sent itemToItem(String statement, String... edges) {
        return new Sent(statement, List.of("edges=" + Arrays.stream(edges).sorted().toList()));
    }

    private static String edge(String sourceId, String targetId) {
        return "{sourceId=" + sourceId + ", targetId=" + targetId + "}";
    }

    private static List<Sent> sentEdges(RecordingClient recorder) {
        return recorder.statements.stream().filter(statement -> statement.cypher().contains("sourceMatches")).map(EdgeWriterTest::normalize).toList();
    }

    private static Sent normalize(Statement statement) {
        List<String> parameters = new ArrayList<>();
        statement.parameters().forEach((name, value) -> parameters.add(name + "=" + describe(value)));
        return new Sent(statement.cypher(), parameters);
    }

    private static String describe(Object value) {
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(element -> element instanceof Map<?, ?> map ? new TreeMap<>(map).toString() : String.valueOf(element))
                    .sorted()
                    .toList()
                    .toString();
        }
        return String.valueOf(value);
    }

    /**
     * A sent statement with its parameters in binding order; list parameters are sorted, because some edge lists follow the iteration order of an
     * identity map.
     */
    private record Sent(String cypher, List<String> parameters) {
    }

    private record Statement(String cypher, Map<String, Object> parameters) {
    }

    /**
     * A {@link Neo4jClient} that records every statement with the values bound to its parameters and answers {@code all()} with the rows of the given
     * function. Every call of the fluent API returns a proxy of the interface the method declares, except {@code to(...)}, which returns the spec on
     * which {@code bind(...)} was called.
     */
    private static final class RecordingClient implements InvocationHandler {

        private final List<Statement> statements = new ArrayList<>();
        private final Function<Statement, List<Map<String, Object>>> rows;
        private final Map<Class<?>, Object> proxies = new HashMap<>();
        private Object pendingValue = "";
        private @Nullable Object bindOwner;

        RecordingClient(Function<Statement, List<Map<String, Object>>> rows) {
            this.rows = rows;
        }

        Neo4jClient client() {
            return (Neo4jClient) proxyOf(Neo4jClient.class);
        }

        private Object proxyOf(Class<?> type) {
            return proxies.computeIfAbsent(type, key -> Proxy.newProxyInstance(Neo4jClient.class.getClassLoader(), new Class<?>[] { key }, this));
        }

        @Override
        public Object invoke(Object self, Method method, Object[] args) {
            switch (method.getName()) {
                case "toString" -> {
                    return "RecordingClient";
                }
                case "hashCode" -> {
                    return System.identityHashCode(self);
                }
                case "equals" -> {
                    return self == args[0];
                }
                case "query" -> statements.add(new Statement((String) args[0], new LinkedHashMap<>()));
                case "bind" -> {
                    pendingValue = Objects.requireNonNull(args[0]);
                    bindOwner = self;
                }
                case "to" -> {
                    statements.getLast().parameters().put((String) args[0], pendingValue);
                    return Objects.requireNonNull(bindOwner);
                }
                default -> {
                }
            }
            Class<?> type = method.getReturnType();
            if (Collection.class.isAssignableFrom(type)) {
                return rows.apply(statements.getLast());
            }
            if (type == Optional.class) {
                return Optional.empty();
            }
            if (type.isInterface()) {
                return proxyOf(type);
            }
            return null;
        }
    }
}
