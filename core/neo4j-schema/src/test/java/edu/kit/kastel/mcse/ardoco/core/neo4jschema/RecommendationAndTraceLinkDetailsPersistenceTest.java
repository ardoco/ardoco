/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedSets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.PreprocessingData;
import edu.kit.kastel.mcse.ardoco.core.api.entity.ModelEntity;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModelWithComponentsAndInterfaces;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnitsAndPackages;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ComputationalObject;
import edu.kit.kastel.mcse.ardoco.core.api.stage.codetraceability.ArchitectureCodeTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.RecommendationModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.SentenceModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityOccurrence;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityToModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.MappingKind;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.text.Sentence;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.api.text.Word;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.MultiHopTransitiveTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.AggregationFunctions;
import edu.kit.kastel.mcse.ardoco.core.common.tuple.Triple;
import edu.kit.kastel.mcse.ardoco.core.data.Confidence;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.NounMappingMapper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ArchitectureModelFactory;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.CodeModelFactory;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.TextFactory;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;
import edu.kit.kastel.mcse.ardoco.naer.model.NamedEntityType;
import edu.kit.kastel.mcse.ardoco.tlr.recommendationgenerator.RecommendedInstanceImpl;
import edu.kit.kastel.mcse.ardoco.tlr.textextraction.NounMappingImpl;

/**
 * Stores the order of the name and type mappings of a recommended instance as an index on its mapping relationships, the aggregation function and
 * claims behind the confidence of a recommended instance and of a recommendation or named-entity trace link, and a multi-hop transitive trace link as
 * its single hops, as a transitive link is stored as its two parts.
 */
@Deterministic
@SpringBootTest(classes = Neo4jPersistenceContext.class)
class RecommendationAndTraceLinkDetailsPersistenceTest extends AbstractNeo4jTest {

    private static final Claimant TEST_CLAIMANT = new Claimant() {
    };
    private static final Claimant SECOND_CLAIMANT = new Claimant() {
    };
    private static final Metamodel ARCHITECTURE_METAMODEL = Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES;
    private static final String TRACE_LINK_ROWS = """
            MATCH (s)-[r:TRACES_TO]->(t)
            RETURN s.ardocoId + ' ' + r.traceLinkType + ' ' + t.ardocoId + ' ' + toString(r.confidence) AS row
            ORDER BY row
            """;

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Autowired
    private Neo4jClient neo4jClient;

    @BeforeEach
    void setUp() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @AfterEach
    void tearDown() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("A batch save stores the position of every name and type mapping of a recommended instance as the index of its relationship")
    void batchSaveStoresMappingOrder() {
        List<NounMapping> mappings = saveTextAndNounMappings();
        RecommendedInstance instance = recommendedInstance(mappings);

        persistenceHandler.saveRecommendedInstances(List.of(instance), ARCHITECTURE_METAMODEL);

        assertMappingOrder(instance);
    }

    @Test
    @DisplayName("A single save stores the position of every name and type mapping of a recommended instance as the index of its relationship")
    void singleSaveStoresMappingOrder() {
        List<NounMapping> mappings = saveTextAndNounMappings();
        RecommendedInstance instance = recommendedInstance(mappings);

        persistenceHandler.saveRecommendedInstance(instance, ARCHITECTURE_METAMODEL);

        assertMappingOrder(instance);
    }

    /**
     * Main's link classes can only chain two hops, since no link starts at a code item. The middle endpoint here is a computational object with the id of
     * the next architecture item, and the chain check of the multi-hop link compares only ids; a code item node with that id stands for it in the graph.
     */
    @Test
    @DisplayName("A multi-hop transitive trace link is stored as its hops, the same relationships as saving the hops one by one")
    void multiHopLinkIsStoredAsItsHops() {
        Text text = TextFactory.createComplexText();
        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);
        ArchitectureModelWithComponentsAndInterfaces architectureModel = ArchitectureModelFactory.createArchitectureModel();
        persistenceHandler.saveModel(ARCHITECTURE_METAMODEL, architectureModel);
        CodeModelWithCompilationUnitsAndPackages codeModel = CodeModelFactory.createCodeModel();
        persistenceHandler.saveModel(Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES, codeModel);

        Sentence sentence = text.getSentences().get(0);
        ArchitectureItem first = architectureModel.getEndpoints().get(0);
        ArchitectureItem second = architectureModel.getEndpoints().get(1);
        CodeItem code = codeModel.getEndpoints().get(0);
        ComputationalObject bridge = new ComputationalObject(second.getId(), new CodeItemRepository(), second.getName());
        neo4jClient.query("CREATE (:ComputationalObject:CodeItem:Traceable {ardocoId: $id, name: $name})")
                .bind(second.getId())
                .to("id")
                .bind(second.getName())
                .to("name")
                .run();

        List<TraceLink<?, ?>> hops = List.of(new SentenceModelTraceLink(sentence, first), new ArchitectureCodeTraceLink(first, bridge),
                new ArchitectureCodeTraceLink(second, code));
        var multiHop = MultiHopTransitiveTraceLink.createTransitiveTraceLink(new SentenceModelTraceLink(sentence, first), new ArchitectureCodeTraceLink(second,
                code), List.of(new ArchitectureCodeTraceLink(first, bridge))).orElseThrow();

        Assertions.assertTrue(persistenceHandler.saveTraceLinks(List.of(multiHop)));
        List<String> fromMultiHop = traceLinkRows();

        neo4jClient.query("MATCH ()-[r:TRACES_TO]->() DELETE r").run();
        Assertions.assertTrue(persistenceHandler.saveTraceLinks(hops));
        List<String> fromHops = traceLinkRows();

        Assertions.assertEquals(3, fromMultiHop.size(), fromMultiHop.toString());
        Assertions.assertEquals(fromHops, fromMultiHop);
    }

    @Test
    @DisplayName("A batch save stores the aggregation function and every claim of a recommended instance's confidence on its node")
    void batchSaveStoresInstanceClaims() {
        List<NounMapping> mappings = saveTextAndNounMappings();
        RecommendedInstance instance = recommendedInstance(mappings);
        instance.addProbability(SECOND_CLAIMANT, 0.25);

        persistenceHandler.saveRecommendedInstances(List.of(instance), ARCHITECTURE_METAMODEL);

        Assertions.assertEquals(expectedClaims(Objects.requireNonNull(instance.getConfidenceCopy())), storedClaims(
                "MATCH (n:RecommendedInstance {ardocoId: $id}) RETURN n.aggregationFunction AS aggregationFunction, n.claimants AS claimants, n.claimValues AS claimValues, n.claimMethods AS claimMethods",
                instance.getId()));
    }

    @Test
    @DisplayName("A single save stores the aggregation function and every claim of a recommended instance's confidence on its node")
    void singleSaveStoresInstanceClaims() {
        List<NounMapping> mappings = saveTextAndNounMappings();
        RecommendedInstance instance = recommendedInstance(mappings);
        instance.addProbability(SECOND_CLAIMANT, 0.25);

        persistenceHandler.saveRecommendedInstance(instance, ARCHITECTURE_METAMODEL);

        Assertions.assertEquals(expectedClaims(Objects.requireNonNull(instance.getConfidenceCopy())), storedClaims(
                "MATCH (n:RecommendedInstance {ardocoId: $id}) RETURN n.aggregationFunction AS aggregationFunction, n.claimants AS claimants, n.claimValues AS claimValues, n.claimMethods AS claimMethods",
                instance.getId()));
    }

    @Test
    @DisplayName("A recommendation trace link stores the aggregation function and every claim of its confidence on its relationship")
    void recommendationLinkStoresItsClaims() {
        List<NounMapping> mappings = saveTextAndNounMappings();
        RecommendedInstance instance = recommendedInstance(mappings);
        persistenceHandler.saveRecommendedInstances(List.of(instance), ARCHITECTURE_METAMODEL);
        ArchitectureModelWithComponentsAndInterfaces architectureModel = ArchitectureModelFactory.createArchitectureModel();
        persistenceHandler.saveModel(ARCHITECTURE_METAMODEL, architectureModel);
        var link = new RecommendationModelTraceLink(instance, architectureModel.getEndpoints().get(0), TEST_CLAIMANT, 0.7);

        Assertions.assertTrue(persistenceHandler.saveTraceLinks(List.of(link)));

        Assertions.assertEquals(expectedClaims(link.getConfidenceCopy()), storedClaims(
                "MATCH (:RecommendedInstance {ardocoId: $id})-[r:TRACES_TO]->() RETURN r.aggregationFunction AS aggregationFunction, r.claimants AS claimants, r.claimValues AS claimValues, r.claimMethods AS claimMethods",
                instance.getId()));
    }

    /**
     * Main's named-entity link offers one claim through its constructor and no way to add more, so a stored link with one claim comes back as that
     * claim of the stand-in claimant.
     */
    @Test
    @DisplayName("A named-entity trace link stores the claims of its confidence and is read back with the stored claim value")
    void nerLinkStoresItsClaimsAndIsReadBack() {
        var occurrence = new NamedArchitectureEntityOccurrence("Gateway", 1);
        var entity = new NamedArchitectureEntity("Gateway", new TreeSet<>(), List.of(occurrence));
        persistenceHandler.saveNamedArchitectureEntity(entity, new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS, NamedEntityType.COMPONENT), false);
        ArchitectureModelWithComponentsAndInterfaces architectureModel = ArchitectureModelFactory.createArchitectureModel();
        persistenceHandler.saveModel(ARCHITECTURE_METAMODEL, architectureModel);
        ArchitectureItem target = architectureModel.getEndpoints().get(0);
        var link = new NamedArchitectureEntityToModelTraceLink(occurrence, target, TEST_CLAIMANT, 0.8);

        Assertions.assertTrue(persistenceHandler.saveTraceLinks(List.of(link)));

        Assertions.assertEquals(expectedClaims(link.getConfidenceCopy()), storedClaims(
                "MATCH (:NamedArchitectureEntityOccurrence {ardocoId: $id})-[r:TRACES_TO]->() RETURN r.aggregationFunction AS aggregationFunction, r.claimants AS claimants, r.claimValues AS claimValues, r.claimMethods AS claimMethods",
                occurrence.getId()));
        SortedMap<String, NamedArchitectureEntityOccurrence> occurrences = new TreeMap<>();
        occurrences.put(occurrence.getId(), occurrence);
        SortedMap<String, ModelEntity> targets = new TreeMap<>();
        targets.put(target.getId(), target);
        List<NamedArchitectureEntityToModelTraceLink> loaded = List.copyOf(persistenceHandler.loadNerTraceLinks(Metamodel.ARCHITECTURE_WITH_COMPONENTS,
                occurrences, targets));
        Assertions.assertEquals(1, loaded.size());
        Confidence restored = loaded.getFirst().getConfidenceCopy();
        Assertions.assertEquals(AggregationFunctions.AVERAGE, restored.getAggregationFunction());
        Assertions.assertEquals(List.of(0.8), restored.getClaims().stream().map(Triple::second).toList());
        Assertions.assertEquals(List.of(NounMappingMapper.RESTORE_CLAIMANT), restored.getClaims().stream().map(Triple::first).toList());
    }

    private static List<Object> expectedClaims(Confidence confidence) {
        List<Triple<Claimant, Double, String>> claims = confidence.getClaims();
        return List.of(confidence.getAggregationFunction().name(), claims.stream().map(claim -> claim.first().getClass().getName()).toList(), claims.stream()
                .map(Triple::second)
                .toList(), claims.stream().map(Triple::third).toList());
    }

    private List<Object> storedClaims(String query, String id) {
        Map<String, Object> row = neo4jClient.query(query).bind(id).to("id").fetch().one().orElseThrow();
        return Arrays.asList(row.get("aggregationFunction"), row.get("claimants"), row.get("claimValues"), row.get("claimMethods"));
    }

    private List<NounMapping> saveTextAndNounMappings() {
        Text text = TextFactory.createComplexText();
        persistenceHandler.savePreprocessedText(text, PreprocessingData.ID);
        List<Word> words = text.getSentences().get(0).getWords().toList();
        List<NounMapping> mappings = List.of(nounMapping(words.get(0)), nounMapping(words.get(1)), nounMapping(words.get(2)));
        persistenceHandler.saveNounMappings(mappings);
        return mappings;
    }

    /** Name mappings and type mappings in an order that differs from the order of saving and from each other. */
    private static RecommendedInstance recommendedInstance(List<NounMapping> mappings) {
        return new RecommendedInstanceImpl("Cart", "component", TEST_CLAIMANT, 0.5, Lists.immutable.with(mappings.get(2), mappings.get(0), mappings.get(1)),
                Lists.immutable.with(mappings.get(1), mappings.get(2)));
    }

    private void assertMappingOrder(RecommendedInstance instance) {
        Assertions.assertEquals(ardocoIds(instance.getNameMappings().castToList()), mappingsByIndex(instance.getId(), "HAS_NAME_MAPPING"));
        Assertions.assertEquals(ardocoIds(instance.getTypeMappings().castToList()), mappingsByIndex(instance.getId(), "HAS_TYPE_MAPPING"));
        Assertions.assertEquals(List.of(0L, 1L, 2L), indexes(instance.getId(), "HAS_NAME_MAPPING"));
        Assertions.assertEquals(List.of(0L, 1L), indexes(instance.getId(), "HAS_TYPE_MAPPING"));
    }

    private static List<String> ardocoIds(List<NounMapping> mappings) {
        List<String> ids = new ArrayList<>();
        for (NounMapping mapping : mappings) {
            ids.add(mapping.getArdocoId());
        }
        return ids;
    }

    private List<String> mappingsByIndex(String instanceId, String relationshipType) {
        List<String> ids = new ArrayList<>();
        for (Map<String, Object> row : neo4jClient.query(
                "MATCH (:RecommendedInstance {ardocoId: $id})-[r:" + relationshipType + "]->(n:NounMapping) " + "RETURN n.ardocoId AS id ORDER BY r.index")
                .bind(instanceId)
                .to("id")
                .fetch()
                .all()) {
            ids.add((String) row.get("id"));
        }
        return ids;
    }

    private List<Long> indexes(String instanceId, String relationshipType) {
        List<Long> indexes = new ArrayList<>();
        for (Map<String, Object> row : neo4jClient.query(
                "MATCH (:RecommendedInstance {ardocoId: $id})-[r:" + relationshipType + "]->() " + "RETURN r.index AS i ORDER BY i")
                .bind(instanceId)
                .to("id")
                .fetch()
                .all()) {
            Object index = row.get("i");
            indexes.add(index == null ? null : ((Number) index).longValue());
        }
        return indexes;
    }

    private List<String> traceLinkRows() {
        List<String> rows = new ArrayList<>();
        for (Map<String, Object> row : neo4jClient.query(TRACE_LINK_ROWS).fetch().all()) {
            rows.add((String) row.get("row"));
        }
        return rows;
    }

    private static NounMapping nounMapping(Word word) {
        return new NounMappingImpl(SortedSets.immutable.with(word), MappingKind.NAME, TEST_CLAIMANT, 1.0, Lists.immutable.with(word), Lists.immutable.with(word
                .getText()));
    }
}
