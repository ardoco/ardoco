/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import edu.kit.kastel.mcse.ardoco.core.api.entity.ArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.entity.ModelEntity;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelStates;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeFile;
import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.api.stage.codetraceability.CodeTraceabilityState;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.ConnectionStates;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.RecommendationModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendationStates;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.text.SentenceEntity;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TransitiveTraceLink;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.common.tuple.Triple;
import edu.kit.kastel.mcse.ardoco.core.data.Confidence;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SentenceNode;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;
import edu.kit.kastel.mcse.ardoco.core.tests.eval.EvaluationProject;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Arcotl;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Ardocode;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Swattr;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Transarc;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ArchitectureConfiguration;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.CodeConfiguration;
import edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema.util.PersistenceTestSupport;
import tools.jackson.databind.JsonNode;

/**
 * Runs each case twice, once with {@code PersistenceBridge::storage=memory} and once with {@code PersistenceBridge::storage=knowledgegraph}, and
 * compares the two runs: both must write the same output files, and the knowledge graph exported by the second run must match the memory state of
 * that run. Every in-memory trace link must be a {@code TRACES_TO} relationship and the other way round, every code file of the run's code models
 * must be a {@code CodeFile} node with the same properties, index and {@code FILE_OF} relationship, every code item must carry its source lines,
 * callee names and imported module names, every model node the content list of its model, the mapping relationships of every recommended
 * instance the order of its name and type mappings, every recommended instance and recommendation trace link the aggregation function and claims of
 * its confidence, no relationship may be dangling, no node or
 * trace link may be duplicated, the graph must have the labels the pipeline writes and none of those it does not, the row counts of the trace-link output
 * files must equal the relationship counts, fixed reference counts must hold for TeaStore and JabRef with TransArC, the persistence code must log
 * no WARN or ERROR, and the database must be empty after the run. The cases are TeaStore and JabRef with TransArC, SWATTR, ArDoCode and ArCoTL,
 * and Teammates, MediaStore and BigBlueButton with TransArC.
 *
 * <p>The test runs only with {@code -Dardoco.tests.memoryVsNeo4j=true}, for example
 *
 * <pre>{@code
 * mvn verify -pl tlr/tests-tlr -am -DskipITs -Dtest=MemoryVsNeo4jConsistencyTest
 *     -Dardoco.tests.memoryVsNeo4j=true -Dsurefire.failIfNoSpecifiedTests=false
 * }</pre>
 *
 * {@code -Dardoco.tests.memoryVsNeo4j.cases} takes a comma-separated list of case names ({@code <project>-<pipeline>}, for example
 * {@code teastore-transarc,jabref-swattr}) and runs only those. Docker must be running, because the knowledge-graph runs use the Testcontainers
 * database of {@link AbstractPersistenceTest}. All eleven cases take about 20 to 45 minutes, most of it the JabRef cases, which is why a normal
 * build and the full {@code verify} skip the test. Run it after a change to what is written to the knowledge graph or how.
 */
@EnabledIfSystemProperty(named = "ardoco.tests.memoryVsNeo4j", matches = "true")
class MemoryVsNeo4jConsistencyTest extends AbstractPersistenceTest {

    private static final org.slf4j.Logger logger = LoggerFactory.getLogger(MemoryVsNeo4jConsistencyTest.class);
    private static final String CASES_FILTER_PROPERTY = "ardoco.tests.memoryVsNeo4j.cases";
    private static final String CASE_ROOT = "target/memory-vs-neo4j/";
    private static final String INPUTS_ROOT = "target/memory-vs-neo4j/inputs/";
    private static final String[] TRACE_LINK_TYPES = { "SENTENCE_ARCHITECTURE", "SENTENCE_CODE", "ARCHITECTURE_CODE", "RECOMMENDATION_ARCHITECTURE",
            "RECOMMENDATION_CODE" };

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void verify(Case testCase) throws Exception {
        clearNeo4jGraph();
        File caseDir = new File(CASE_ROOT + testCase.name());
        File memoryDir = new File(caseDir, "memory");
        File neo4jDir = new File(caseDir, "neo4j");
        deleteRecursively(caseDir.toPath());
        Files.createDirectories(memoryDir.toPath());
        Files.createDirectories(neo4jDir.toPath());

        ArdocoRunner memoryRunner = testCase.runnerFactory().apply(getConfigsWithMemoryStorage(), memoryDir);
        testRunnerAssertions(memoryRunner);
        ArdocoResult memoryResult = memoryRunner.run();
        Assertions.assertNotNull(memoryResult, testCase.name() + ": memory run must produce a result");
        Map<String, String> memoryFiles = readOutputFiles(memoryDir);

        Logger persistenceLogger = (Logger) LoggerFactory.getLogger("edu.kit.kastel.mcse.ardoco.core.neo4jschema");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        persistenceLogger.addAppender(appender);
        ArdocoResult neo4jResult;
        DataRepository dataRepository;
        try {
            ArdocoRunner neo4jRunner = testCase.runnerFactory().apply(getConfigsWithNeo4jStorage(), neo4jDir);
            testRunnerAssertions(neo4jRunner);
            dataRepository = neo4jRunner.getArdoco().getDataRepository();
            neo4jResult = neo4jRunner.run();
        } finally {
            persistenceLogger.detachAppender(appender);
        }
        Assertions.assertNotNull(neo4jResult, testCase.name() + ": neo4j run must produce a result");
        Map<String, String> neo4jFiles = readOutputFiles(neo4jDir);

        List<String> warningsAndErrors = appender.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
                .map(event -> event.getLevel() + " " + event.getFormattedMessage())
                .toList();
        Assertions.assertTrue(warningsAndErrors.isEmpty(), testCase.name() + ": unexpected persistence WARN/ERROR events: " + warningsAndErrors);

        Assertions.assertEquals(memoryFiles.keySet(), neo4jFiles.keySet(), testCase.name() + ": output file sets must match between runs");
        for (var entry : memoryFiles.entrySet()) {
            Assertions.assertEquals(normalize(entry.getValue()), normalize(neo4jFiles.get(entry.getKey())), testCase.name() + ": " + entry
                    .getKey() + " must match between the memory and neo4j runs");
        }

        File exportedJsonFile = new File(neo4jDir, "knowledgeGraph_" + testCase.project() + ".json");
        Assertions.assertTrue(exportedJsonFile.isFile(), testCase.name() + ": exported knowledge graph JSON must exist");
        PersistenceTestSupport.ExportedGraph graph = PersistenceTestSupport.ExportedGraph.read(exportedJsonFile);

        checkGraphShape(testCase, graph);
        compareCodeFiles(testCase, dataRepository, graph);
        compareStoredDetails(testCase, dataRepository, graph);

        Set<String> expectedKeys = collectExpectedTraceLinks(dataRepository);
        Set<String> actualKeys = graph.traceLinkKeys();
        StringBuilder sizesLog = new StringBuilder(testCase.name());
        sizesLog.append(": persistence WARN/ERROR events=").append(warningsAndErrors.size());
        sizesLog.append(" expected total=").append(expectedKeys.size()).append(" actual total=").append(actualKeys.size());
        for (String type : TRACE_LINK_TYPES) {
            sizesLog.append(" ")
                    .append(type)
                    .append(" expected=")
                    .append(countByType(expectedKeys, type))
                    .append(" actual=")
                    .append(countByType(actualKeys, type));
        }
        logger.info(sizesLog.toString());
        Set<String> missingFromGraph = new HashSet<>(expectedKeys);
        missingFromGraph.removeAll(actualKeys);
        Set<String> unexpectedInGraph = new HashSet<>(actualKeys);
        unexpectedInGraph.removeAll(expectedKeys);
        Assertions.assertEquals(Set.of(), missingFromGraph, testCase.name() + ": in-memory trace links missing from the exported graph");
        Assertions.assertEquals(Set.of(), unexpectedInGraph, testCase.name() + ": exported graph trace links with no matching in-memory link");

        for (var fileCheck : testCase.fileRowChecksByType().entrySet()) {
            String fileName = fileCheck.getKey();
            String type = fileCheck.getValue();
            String content = neo4jFiles.get(fileName);
            Assertions.assertNotNull(content, testCase.name() + ": expected " + fileName + " to exist for this file row check");
            long rows = dataRows(content);
            long edges = countByType(actualKeys, type);
            Assertions.assertEquals(edges, rows, testCase.name() + ": " + fileName + " row count must match the " + type + " edge count");
        }

        if (testCase.fixedTraceLinkCounts() != null) {
            for (var fixedEntry : testCase.fixedTraceLinkCounts().entrySet()) {
                Assertions.assertEquals((long) fixedEntry.getValue(), countByType(actualKeys, fixedEntry.getKey()), testCase
                        .name() + ": known-reference " + fixedEntry.getKey() + " count must hold");
            }
        }

        if (testCase.fixedCensus() != null) {
            Assertions.assertEquals(testCase.fixedCensus().nodeCount(), graph.nodeCount(), testCase.name() + ": known-reference node count must hold");
            Assertions.assertEquals(testCase.fixedCensus().relationshipCount(), graph.relationshipCount(), testCase
                    .name() + ": known-reference relationship count must hold");
            Assertions.assertEquals(testCase.fixedCensus().codeItemCount(), graph.countNodesWithLabel("CodeItem"), testCase
                    .name() + ": known-reference CodeItem count must hold");
        }

        Long remainingNodes = neo4jClient.query("MATCH (n) RETURN count(n) AS c")
                .fetchAs(Long.class)
                .mappedBy((typeSystem, neo4jRecord) -> neo4jRecord.get("c").asLong())
                .one()
                .orElse(-1L);
        Assertions.assertEquals(0L, remainingNodes, testCase.name() + ": the database must be empty after the neo4j run");
    }

    static Stream<Case> cases() {
        String filterProperty = System.getProperty(CASES_FILTER_PROPERTY, "");
        Set<String> filter = filterProperty.isBlank() ?
                Set.of() :
                Set.of(filterProperty.split(",")).stream().map(String::trim).collect(java.util.stream.Collectors.toSet());

        List<Case> all = new ArrayList<>();
        all.add(teaStoreCase("transarc", MemoryVsNeo4jConsistencyTest::transarc, Set.of(), transarcRequiredLabels(), transarcFileChecks(), Map.of(
                "SENTENCE_ARCHITECTURE", 20, "SENTENCE_CODE", 100, "ARCHITECTURE_CODE", 155, "RECOMMENDATION_CODE", 25, "RECOMMENDATION_ARCHITECTURE", 7),
                new FixedCensus(5714, 19277, 3819)));
        all.add(teaStoreCase("swattr", MemoryVsNeo4jConsistencyTest::swattr, codeLabels(), swattrRequiredLabels(), swattrFileChecks(), null, null));
        all.add(teaStoreCase("ardocode", MemoryVsNeo4jConsistencyTest::ardocode, architectureLabels(), ardocodeRequiredLabels(), Map.of(), null, null));
        all.add(teaStoreCase("arcotl", MemoryVsNeo4jConsistencyTest::arcotl, textLabels(), arcotlRequiredLabels(), arcotlFileChecks(), null, null));

        all.add(evaluationProjectCase(EvaluationProject.JABREF, "transarc", MemoryVsNeo4jConsistencyTest::transarc, Set.of(), transarcRequiredLabels(),
                transarcFileChecks(), Map.of("SENTENCE_ARCHITECTURE", 20, "SENTENCE_CODE", 31, "ARCHITECTURE_CODE", 1949, "RECOMMENDATION_CODE", 18,
                        "RECOMMENDATION_ARCHITECTURE", 5), new FixedCensus(31266, 66830, 27857)));
        all.add(evaluationProjectCase(EvaluationProject.JABREF, "swattr", MemoryVsNeo4jConsistencyTest::swattr, codeLabels(), swattrRequiredLabels(),
                swattrFileChecks(), null, null));
        all.add(evaluationProjectCase(EvaluationProject.JABREF, "ardocode", MemoryVsNeo4jConsistencyTest::ardocode, architectureLabels(),
                ardocodeRequiredLabels(), Map.of(), null, null));
        all.add(evaluationProjectCase(EvaluationProject.JABREF, "arcotl", MemoryVsNeo4jConsistencyTest::arcotl, textLabels(), arcotlRequiredLabels(),
                arcotlFileChecks(), null, null));

        all.add(evaluationProjectCase(EvaluationProject.TEAMMATES, "transarc", MemoryVsNeo4jConsistencyTest::transarc, Set.of(), transarcRequiredLabels(),
                transarcFileChecks(), null, null));
        all.add(evaluationProjectCase(EvaluationProject.MEDIASTORE, "transarc", MemoryVsNeo4jConsistencyTest::transarc, Set.of(), transarcRequiredLabels(),
                transarcFileChecks(), null, null));
        all.add(evaluationProjectCase(EvaluationProject.BIGBLUEBUTTON, "transarc", MemoryVsNeo4jConsistencyTest::transarc, Set.of(), transarcRequiredLabels(),
                transarcFileChecks(), null, null));

        if (filter.isEmpty()) {
            return all.stream();
        }
        return all.stream().filter(c -> filter.contains(c.name()));
    }

    private static Case teaStoreCase(String pipelineName, PipelineFactory factory, Set<String> forbiddenLabels, Set<String> requiredLabels,
            Map<String, String> fileRowChecksByType, Map<String, Integer> fixedTraceLinkCounts, FixedCensus fixedCensus) {
        File text = copyClasspathResource("/teastore.txt", "teastore.txt");
        File architecture = copyClasspathResource("/teastore.repository", "teastore.repository");
        File code = copyClasspathResource("/code/teastore/codeModel.acm", "teastore-codeModel.acm");
        return new Case("teastore", pipelineName, (configs, outputDir) -> factory.build("teastore", text, architecture, code, configs, outputDir),
                forbiddenLabels, requiredLabels, fileRowChecksByType, fixedTraceLinkCounts, fixedCensus);
    }

    private static File copyClasspathResource(String classpathName, String targetFileName) {
        try {
            File directory = new File(INPUTS_ROOT);
            Files.createDirectories(directory.toPath());
            File file = new File(directory, targetFileName);
            try (InputStream in = MemoryVsNeo4jConsistencyTest.class.getResourceAsStream(classpathName)) {
                Files.copy(in, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return file;
        } catch (IOException e) {
            throw new IllegalStateException("Could not copy classpath resource " + classpathName, e);
        }
    }

    private static Case evaluationProjectCase(EvaluationProject project, String pipelineName, PipelineFactory factory, Set<String> forbiddenLabels,
            Set<String> requiredLabels, Map<String, String> fileRowChecksByType, Map<String, Integer> fixedTraceLinkCounts, FixedCensus fixedCensus) {
        String projectName = project.name().toLowerCase();
        File text = project.getTextFile();
        File architecture = project.getArchitectureModel(ModelFormat.PCM);
        File code = project.getCodeModelFromResources();
        return new Case(projectName, pipelineName, (configs, outputDir) -> factory.build(projectName, text, architecture, code, configs, outputDir),
                forbiddenLabels, requiredLabels, fileRowChecksByType, fixedTraceLinkCounts, fixedCensus);
    }

    private static ArdocoRunner transarc(String projectName, File text, File architecture, File code, ImmutableSortedMap<String, String> configs,
            File outputDir) {
        var runner = new Transarc(projectName);
        runner.setUp(text, new ArchitectureConfiguration(architecture, ModelFormat.PCM), new CodeConfiguration(code,
                CodeConfiguration.CodeConfigurationType.ACM_FILE), configs, outputDir);
        return runner;
    }

    private static ArdocoRunner swattr(String projectName, File text, File architecture, File code, ImmutableSortedMap<String, String> configs,
            File outputDir) {
        var runner = new Swattr(projectName);
        runner.setUp(text, new ArchitectureConfiguration(architecture, ModelFormat.PCM), configs, outputDir);
        return runner;
    }

    private static ArdocoRunner ardocode(String projectName, File text, File architecture, File code, ImmutableSortedMap<String, String> configs,
            File outputDir) {
        var runner = new Ardocode(projectName);
        runner.setUp(text, new CodeConfiguration(code, CodeConfiguration.CodeConfigurationType.ACM_FILE), configs, outputDir);
        return runner;
    }

    private static ArdocoRunner arcotl(String projectName, File text, File architecture, File code, ImmutableSortedMap<String, String> configs,
            File outputDir) {
        var runner = new Arcotl(projectName);
        runner.setUp(new ArchitectureConfiguration(architecture, ModelFormat.PCM), new CodeConfiguration(code,
                CodeConfiguration.CodeConfigurationType.ACM_FILE), configs, outputDir);
        return runner;
    }

    private static Set<String> codeLabels() {
        return Set.of("CodeItem", "CodePackage", "CodeModule", "CodeAssembly", "ControlElement", "CodeCompilationUnit", "ClassUnit", "InterfaceUnit");
    }

    private static Set<String> architectureLabels() {
        return Set.of("ArchitectureComponent", "ArchitectureInterface", "ArchitectureMethod", "ArchitectureItem");
    }

    private static Set<String> textLabels() {
        return Set.of("Text", "Sentence", "Word", "Phrase", "NounMapping", "RecommendedInstance");
    }

    private static Set<String> transarcRequiredLabels() {
        return Set.of("Text", "Sentence", "Word", "Phrase", "NounMapping", "RecommendedInstance", "ArchitectureItem", "CodeItem", "RunMetadata", "Project");
    }

    private static Set<String> swattrRequiredLabels() {
        return Set.of("Text", "Sentence", "Word", "Phrase", "NounMapping", "RecommendedInstance", "ArchitectureItem", "RunMetadata", "Project");
    }

    private static Set<String> ardocodeRequiredLabels() {
        return Set.of("Text", "Sentence", "Word", "Phrase", "NounMapping", "RecommendedInstance", "CodeItem", "RunMetadata", "Project");
    }

    private static Set<String> arcotlRequiredLabels() {
        return Set.of("ArchitectureItem", "CodeItem", "RunMetadata");
    }

    private static Map<String, String> transarcFileChecks() {
        return Map.of("sadSamTlr_%s.csv", "SENTENCE_ARCHITECTURE", "samCodeTlr_%s.csv", "ARCHITECTURE_CODE");
    }

    private static Map<String, String> swattrFileChecks() {
        return Map.of("sadSamTlr_%s.csv", "SENTENCE_ARCHITECTURE");
    }

    private static Map<String, String> arcotlFileChecks() {
        return Map.of("samCodeTlr_%s.csv", "ARCHITECTURE_CODE");
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private static Map<String, String> readOutputFiles(File directory) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        File[] children = directory.listFiles();
        if (children == null) {
            return files;
        }
        for (File child : children) {
            if (child.isFile() && !child.getName().endsWith(".json") && !child.getName().equals("wallMs.txt")) {
                files.put(child.getName(), Files.readString(child.toPath(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }

    private static String normalize(String content) {
        if (content == null) {
            return null;
        }
        return content.lines().filter(line -> !line.matches("^\\d{4}-\\d{2}-\\d{2}.*")).sorted().collect(java.util.stream.Collectors.joining("\n"));
    }

    private static long dataRows(String content) {
        return content.lines().skip(1).filter(line -> !line.isBlank()).count();
    }

    private static Set<String> collectExpectedTraceLinks(DataRepository dataRepository) {
        Set<String> keys = new HashSet<>();
        var connectionStatesOptional = dataRepository.getData(ConnectionStates.ID, ConnectionStates.class);
        if (connectionStatesOptional.isPresent()) {
            ConnectionStates connectionStates = connectionStatesOptional.get();
            for (Metamodel metamodel : PersistenceTestSupport.activeMetamodels(dataRepository)) {
                var connectionState = connectionStates.getConnectionState(metamodel);
                if (connectionState == null) {
                    continue;
                }
                String sentenceType = metamodel.isArchitectureModel() ? "SENTENCE_ARCHITECTURE" : "SENTENCE_CODE";
                for (TraceLink<SentenceEntity, ModelEntity> link : connectionState.getTraceLinks()) {
                    keys.add(key(sentenceKey(link.getFirstEndpoint()), modelKey(link.getSecondEndpoint()), sentenceType));
                }
                String recommendationType = metamodel.isArchitectureModel() ? "RECOMMENDATION_ARCHITECTURE" : "RECOMMENDATION_CODE";
                for (TraceLink<RecommendedInstance, ModelEntity> link : connectionState.getInstanceLinks()) {
                    keys.add(key(link.getFirstEndpoint().getId(), modelKey(link.getSecondEndpoint()), recommendationType));
                }
            }
        }
        var codeTraceabilityOptional = dataRepository.getData(CodeTraceabilityState.ID, CodeTraceabilityState.class);
        if (codeTraceabilityOptional.isPresent()) {
            CodeTraceabilityState codeTraceabilityState = codeTraceabilityOptional.get();
            for (TraceLink<? extends ArchitectureEntity, ? extends ModelEntity> link : codeTraceabilityState.getSamCodeTraceLinks()) {
                keys.add(key(modelKey(link.getFirstEndpoint()), modelKey(link.getSecondEndpoint()), "ARCHITECTURE_CODE"));
            }
            for (TraceLink<SentenceEntity, ? extends ModelEntity> link : codeTraceabilityState.getSadCodeTraceLinks()) {
                if (link instanceof TransitiveTraceLink<?, ?> transitive) {
                    // The legs of a SAD-code transitive link are SAD-SAM and SAM-code trace links.
                    @SuppressWarnings("unchecked") TraceLink<SentenceEntity, ? extends ModelEntity> firstLeg = (TraceLink<SentenceEntity, ? extends ModelEntity>) transitive
                            .getFirstTraceLink();
                    // The legs of a SAD-code transitive link are SAD-SAM and SAM-code trace links.
                    @SuppressWarnings("unchecked") TraceLink<? extends ModelEntity, ? extends ModelEntity> secondLeg = (TraceLink<? extends ModelEntity, ? extends ModelEntity>) transitive
                            .getSecondTraceLink();
                    keys.add(key(sentenceKey(firstLeg.getFirstEndpoint()), modelKey(firstLeg.getSecondEndpoint()), "SENTENCE_ARCHITECTURE"));
                    keys.add(key(modelKey(secondLeg.getFirstEndpoint()), modelKey(secondLeg.getSecondEndpoint()), "ARCHITECTURE_CODE"));
                } else {
                    keys.add(key(sentenceKey(link.getFirstEndpoint()), modelKey(link.getSecondEndpoint()), "SENTENCE_CODE"));
                }
            }
        }
        return keys;
    }

    private static String key(String sourceId, String targetId, String type) {
        return sourceId + "|" + targetId + "|" + type;
    }

    private static long countByType(Set<String> keys, String type) {
        return keys.stream().filter(k -> k.endsWith("|" + type)).count();
    }

    /**
     * Counts the keys (sorted label set, ardocoId) that more than one node of the exported graph carries; nodes without an ardocoId are
     * ignored. Two different kinds of node may share an ardocoId, the same kind may not.
     *
     * @param graph the exported graph
     * @return the number of duplicate (label set, ardocoId) keys
     */
    private static long countDuplicateLabelSetAndArdocoId(PersistenceTestSupport.ExportedGraph graph) {
        Map<String, Integer> counts = new TreeMap<>();
        for (JsonNode node : graph.nodes()) {
            JsonNode ardocoId = node.get("properties").get("ardocoId");
            if (ardocoId == null) {
                continue;
            }
            List<String> labels = new ArrayList<>();
            for (JsonNode label : node.get("labels")) {
                labels.add(label.asText());
            }
            labels.sort(Comparator.naturalOrder());
            counts.merge(String.join(":", labels) + "|" + ardocoId.asText(), 1, Integer::sum);
        }
        return counts.values().stream().filter(count -> count > 1).count();
    }

    private static String sentenceKey(SentenceEntity sentenceEntity) {
        var sentence = sentenceEntity.getSentence();
        return SentenceNode.idOf(sentence.getSentenceNumber(), sentence.getText());
    }

    private static String modelKey(ModelEntity modelEntity) {
        return modelEntity.getId();
    }

    @FunctionalInterface
    private interface PipelineFactory {
        ArdocoRunner build(String projectName, File text, File architecture, File code, ImmutableSortedMap<String, String> configs, File outputDir);
    }

    private static void checkGraphShape(Case testCase, PersistenceTestSupport.ExportedGraph graph) {
        Assertions.assertEquals(1L, graph.countNodesWithLabel("RunMetadata"), testCase.name() + ": exactly one RunMetadata node is expected");
        Assertions.assertEquals(0L, graph.countDanglingRelationships(), testCase.name() + ": no relationship may reference a missing node");
        Assertions.assertEquals(0L, graph.countDuplicateTraceLinks(), testCase.name() + ": no duplicate (source, target, type) TRACES_TO edge is expected");
        Assertions.assertEquals(0L, countDuplicateLabelSetAndArdocoId(graph), testCase
                .name() + ": no two Traceable nodes with the same label set and the same ardocoId are expected");
        for (String forbiddenLabel : testCase.forbiddenLabels()) {
            Assertions.assertEquals(0L, graph.countNodesWithLabel(forbiddenLabel), testCase
                    .name() + ": label " + forbiddenLabel + " must not appear for this pipeline");
        }
        for (String requiredLabel : testCase.requiredLabels()) {
            Assertions.assertTrue(graph.countNodesWithLabel(requiredLabel) > 0, testCase
                    .name() + ": label " + requiredLabel + " must appear for this pipeline");
        }
    }

    private static void compareStoredDetails(Case testCase, DataRepository dataRepository, PersistenceTestSupport.ExportedGraph graph) {
        Assertions.assertEquals(expectedCodeItemFields(dataRepository), exportedCodeItemFields(graph), testCase
                .name() + ": every code item must carry its source lines, callee names and imported module names");
        Assertions.assertEquals(expectedModelContent(dataRepository), exportedModelContent(graph), testCase
                .name() + ": every model node must carry the content list of its model in order");
        Assertions.assertEquals(expectedMappingOrder(dataRepository), exportedMappingOrder(graph), testCase
                .name() + ": the mapping relationships of every recommended instance must carry the order of its name and type mappings");
        Assertions.assertEquals(expectedClaims(dataRepository), exportedClaims(graph), testCase
                .name() + ": every recommended instance and recommendation trace link must carry the aggregation function and claims of its confidence");
    }

    /**
     * Checks that the exported graph has one {@code CodeFile} node per code file of the run's code models and that each node carries the id,
     * properties, index and {@code FILE_OF} target of its code file.
     */
    private static void compareCodeFiles(Case testCase, DataRepository dataRepository, PersistenceTestSupport.ExportedGraph graph) {
        Assertions.assertEquals(countCodeFiles(dataRepository), graph.countNodesWithLabel("CodeFile"), testCase
                .name() + ": one CodeFile node per code file of the run's code models is expected");
        Assertions.assertEquals(expectedCodeFiles(dataRepository), exportedCodeFiles(graph), testCase
                .name() + ": every CodeFile node must carry the id, properties, index and FILE_OF target of its code file");
    }

    /**
     * Counts the distinct code files (by id) of all code models of a run.
     */
    private static long countCodeFiles(DataRepository dataRepository) {
        Set<String> codeFileIds = new HashSet<>();
        var modelStates = dataRepository.getData(ModelStates.ID, ModelStates.class);
        if (modelStates.isPresent()) {
            for (Metamodel metamodel : modelStates.get().getMetamodels()) {
                if (metamodel.isCodeModel() && modelStates.get().getModel(metamodel) instanceof CodeModel codeModel) {
                    for (CodeFile codeFile : codeModel.getCodeFiles()) {
                        codeFileIds.add(codeFile.getId());
                    }
                }
            }
        }
        return codeFileIds.size();
    }

    /**
     * Describes the code files of all code models of a run, one row per code file id, sorted: id, name, path elements, extension, compilation unit
     * id, the index of the file in its model's list and the compilation unit its {@code FILE_OF} relationship must point to. A file that two code
     * models list differently gets both rows joined, so it cannot match the graph.
     */
    private static List<String> expectedCodeFiles(DataRepository dataRepository) {
        Map<String, String> rows = new TreeMap<>();
        var modelStates = dataRepository.getData(ModelStates.ID, ModelStates.class);
        if (modelStates.isPresent()) {
            for (Metamodel metamodel : modelStates.get().getMetamodels()) {
                if (metamodel.isCodeModel() && modelStates.get().getModel(metamodel) instanceof CodeModel codeModel) {
                    List<CodeFile> codeFiles = codeModel.getCodeFiles();
                    for (int index = 0; index < codeFiles.size(); index++) {
                        CodeFile codeFile = codeFiles.get(index);
                        List<String> fileOf = codeFile.getCompilationUnitId().map(List::of).orElse(List.of());
                        String row = codeFileRow(codeFile.getId(), codeFile.getName(), codeFile.getPathElements(), codeFile.getExtension(), codeFile
                                .getCompilationUnitId()
                                .orElse(null), List.of((long) index), fileOf);
                        rows.merge(codeFile.getId(), row, (first, second) -> first.equals(second) ? first : first + " / " + second);
                    }
                }
            }
        }
        List<String> sorted = new ArrayList<>(rows.values());
        sorted.sort(Comparator.naturalOrder());
        return sorted;
    }

    /**
     * Describes the {@code CodeFile} nodes of an exported graph in the form of {@link #expectedCodeFiles(DataRepository)}: the properties of each node,
     * the {@code index} of every {@code HAS_CODE_FILE} relationship ending at it and the {@code ardocoId} of every {@code FILE_OF} target.
     */
    private static List<String> exportedCodeFiles(PersistenceTestSupport.ExportedGraph graph) {
        Map<String, JsonNode> nodesById = new HashMap<>();
        for (JsonNode node : graph.nodes()) {
            nodesById.put(node.get("id").asText(), node);
        }
        Map<String, List<Long>> indices = new HashMap<>();
        Map<String, List<String>> fileOfTargets = new HashMap<>();
        for (JsonNode relationship : graph.relationships()) {
            String type = relationship.get("type").asText();
            if ("HAS_CODE_FILE".equals(type)) {
                indices.computeIfAbsent(relationship.get("endNodeId").asText(), ignored -> new ArrayList<>())
                        .add(relationship.get("properties").get("index").asLong());
            } else if ("FILE_OF".equals(type)) {
                JsonNode target = nodesById.get(relationship.get("endNodeId").asText());
                fileOfTargets.computeIfAbsent(relationship.get("startNodeId").asText(), ignored -> new ArrayList<>())
                        .add(target == null ? null : textOrNull(target.get("properties"), "ardocoId"));
            }
        }
        List<String> rows = new ArrayList<>();
        for (JsonNode node : graph.nodes()) {
            if (!node.get("labels").toString().contains("\"CodeFile\"")) {
                continue;
            }
            JsonNode properties = node.get("properties");
            List<String> pathElements = new ArrayList<>();
            JsonNode storedPathElements = properties.get("pathElements");
            if (storedPathElements != null) {
                for (JsonNode pathElement : storedPathElements) {
                    pathElements.add(pathElement.asText());
                }
            }
            String nodeId = node.get("id").asText();
            rows.add(codeFileRow(textOrNull(properties, "ardocoId"), textOrNull(properties, "name"), pathElements, textOrNull(properties, "extension"),
                    textOrNull(properties, "compilationUnitId"), indices.getOrDefault(nodeId, List.of()), fileOfTargets.getOrDefault(nodeId, List.of())));
        }
        rows.sort(Comparator.naturalOrder());
        return rows;
    }

    private static String codeFileRow(String id, String name, List<String> pathElements, String extension, String compilationUnitId, List<Long> indices,
            List<String> fileOf) {
        List<Long> sortedIndices = new ArrayList<>(indices);
        sortedIndices.sort(Comparator.naturalOrder());
        List<String> sortedFileOf = new ArrayList<>(fileOf);
        sortedFileOf.sort(Comparator.nullsFirst(Comparator.naturalOrder()));
        return id + " name=" + name + " path=" + pathElements + " extension=" + extension + " compilationUnitId=" + compilationUnitId + " index=" + sortedIndices + " fileOf=" + sortedFileOf;
    }

    /**
     * Describes the source lines, callee names and imported module names of every code item of the run's code models that has any of them, one row
     * per item id, sorted. The values are taken from the item's own serialization, so a missing list stays apart from an empty one.
     */
    private static List<String> expectedCodeItemFields(DataRepository dataRepository) {
        Map<String, String> rows = new TreeMap<>();
        var objectMapper = JsonHandling.createObjectMapper();
        for (CodeModel codeModel : codeModels(dataRepository)) {
            for (var item : codeModel.createCodeModelDto().codeItemRepository().getRepository().values()) {
                String row = codeItemFieldsRow(item.getId(), objectMapper.valueToTree(item));
                if (row != null) {
                    rows.merge(item.getId(), row, (first, second) -> first.equals(second) ? first : first + " / " + second);
                }
            }
        }
        return new ArrayList<>(rows.values());
    }

    /**
     * Describes the {@code CodeItem} nodes of an exported graph in the form of {@link #expectedCodeItemFields(DataRepository)}.
     */
    private static List<String> exportedCodeItemFields(PersistenceTestSupport.ExportedGraph graph) {
        Map<String, String> rows = new TreeMap<>();
        for (JsonNode node : graph.nodes()) {
            if (!node.get("labels").toString().contains("\"CodeItem\"")) {
                continue;
            }
            JsonNode properties = node.get("properties");
            String id = textOrNull(properties, "ardocoId");
            String row = codeItemFieldsRow(id, properties);
            if (row != null) {
                rows.merge(String.valueOf(id), row, (first, second) -> first + " / " + second);
            }
        }
        return new ArrayList<>(rows.values());
    }

    private static @Nullable String codeItemFieldsRow(@Nullable String id, JsonNode fields) {
        String[] keys = { "startLine", "endLine", "calleeNames", "importedModuleNames" };
        StringBuilder row = new StringBuilder(String.valueOf(id));
        boolean any = false;
        for (String key : keys) {
            JsonNode value = fields.get(key);
            boolean present = value != null && !value.isNull();
            any |= present;
            row.append(' ').append(key).append('=').append(present ? value.toString() : "absent");
        }
        return any ? row.toString() : null;
    }

    /**
     * Describes the content list of every model of the run, one row per metamodel: the code models' lists as they serialize them, the architecture
     * models' lists of item ids.
     */
    private static List<String> expectedModelContent(DataRepository dataRepository) {
        List<String> rows = new ArrayList<>();
        var modelStates = dataRepository.getData(ModelStates.ID, ModelStates.class);
        if (modelStates.isPresent()) {
            for (Metamodel metamodel : modelStates.get().getMetamodels()) {
                var model = modelStates.get().getModel(metamodel);
                if (model instanceof CodeModel codeModel) {
                    rows.add(metamodel.name() + " " + codeModel.createCodeModelDto().content());
                } else if (model instanceof ArchitectureModel architectureModel) {
                    rows.add(metamodel.name() + " " + architectureModel.getContent().stream().map(ArchitectureItem::getId).toList());
                }
            }
        }
        rows.sort(Comparator.naturalOrder());
        return rows;
    }

    /**
     * Describes the {@code contentIds} of the {@code CodeModel} and {@code ArchitectureModel} nodes of an exported graph in the form of
     * {@link #expectedModelContent(DataRepository)}.
     */
    private static List<String> exportedModelContent(PersistenceTestSupport.ExportedGraph graph) {
        List<String> rows = new ArrayList<>();
        for (JsonNode node : graph.nodes()) {
            String labels = node.get("labels").toString();
            if (!labels.contains("\"CodeModel\"") && !labels.contains("\"ArchitectureModel\"")) {
                continue;
            }
            JsonNode properties = node.get("properties");
            List<String> contentIds = new ArrayList<>();
            JsonNode stored = properties.get("contentIds");
            if (stored != null) {
                for (JsonNode id : stored) {
                    contentIds.add(id.asText());
                }
            }
            rows.add(textOrNull(properties, "metamodel") + " " + contentIds);
        }
        rows.sort(Comparator.naturalOrder());
        return rows;
    }

    /**
     * Describes the name and type mappings of every recommended instance of the run, one row per instance id, sorted: the noun mapping ids in the order
     * of the instance's lists, each id once, as the graph stores them.
     */
    private static List<String> expectedMappingOrder(DataRepository dataRepository) {
        Map<String, String> rows = new TreeMap<>();
        var recommendationStates = dataRepository.getData(RecommendationStates.ID, RecommendationStates.class);
        if (recommendationStates.isPresent()) {
            for (Metamodel metamodel : PersistenceTestSupport.activeMetamodels(dataRepository)) {
                var recommendationState = recommendationStates.get().getRecommendationState(metamodel);
                if (recommendationState == null) {
                    continue;
                }
                for (RecommendedInstance instance : recommendationState.getRecommendedInstances()) {
                    String row = mappingRow(instance.getId(), distinctIds(instance.getNameMappings().castToList()), distinctIds(instance.getTypeMappings()
                            .castToList()));
                    rows.merge(instance.getId(), row, (first, second) -> first.equals(second) ? first : first + " / " + second);
                }
            }
        }
        return new ArrayList<>(rows.values());
    }

    private static List<String> distinctIds(List<NounMapping> mappings) {
        Set<String> ids = new LinkedHashSet<>();
        for (NounMapping mapping : mappings) {
            ids.add(mapping.getArdocoId());
        }
        return new ArrayList<>(ids);
    }

    /**
     * Describes the {@code RecommendedInstance} nodes of an exported graph in the form of {@link #expectedMappingOrder(DataRepository)}, ordering the
     * noun mappings of each instance by the {@code index} of their {@code HAS_NAME_MAPPING} and {@code HAS_TYPE_MAPPING} relationships.
     */
    private static List<String> exportedMappingOrder(PersistenceTestSupport.ExportedGraph graph) {
        Map<String, String> ardocoIdByNode = new HashMap<>();
        List<String> instanceNodes = new ArrayList<>();
        for (JsonNode node : graph.nodes()) {
            String nodeId = node.get("id").asText();
            ardocoIdByNode.put(nodeId, textOrNull(node.get("properties"), "ardocoId"));
            if (node.get("labels").toString().contains("\"RecommendedInstance\"")) {
                instanceNodes.add(nodeId);
            }
        }
        Map<String, TreeMap<Long, String>> names = new HashMap<>();
        Map<String, TreeMap<Long, String>> types = new HashMap<>();
        for (JsonNode relationship : graph.relationships()) {
            String type = relationship.get("type").asText();
            Map<String, TreeMap<Long, String>> target = "HAS_NAME_MAPPING".equals(type) ? names : "HAS_TYPE_MAPPING".equals(type) ? types : null;
            if (target != null) {
                JsonNode index = relationship.get("properties").get("index");
                target.computeIfAbsent(relationship.get("startNodeId").asText(), ignored -> new TreeMap<>())
                        .put(index == null ? -1L : index.asLong(), ardocoIdByNode.get(relationship.get("endNodeId").asText()));
            }
        }
        Map<String, String> rows = new TreeMap<>();
        for (String nodeId : instanceNodes) {
            String ardocoId = ardocoIdByNode.get(nodeId);
            rows.merge(String.valueOf(ardocoId), mappingRow(ardocoId, new ArrayList<>(names.getOrDefault(nodeId, new TreeMap<>()).values()), new ArrayList<>(
                    types.getOrDefault(nodeId, new TreeMap<>()).values())), (first, second) -> first + " / " + second);
        }
        return new ArrayList<>(rows.values());
    }

    /**
     * Describes the confidence of every recommended instance and every recommendation trace link of the run, one row per instance id or per (source,
     * target, type) of a link, sorted: the aggregation function and the claimant class names, values and methods in claim order.
     */
    private static List<String> expectedClaims(DataRepository dataRepository) {
        Map<String, String> rows = new TreeMap<>();
        var recommendationStates = dataRepository.getData(RecommendationStates.ID, RecommendationStates.class);
        var connectionStates = dataRepository.getData(ConnectionStates.ID, ConnectionStates.class);
        for (Metamodel metamodel : PersistenceTestSupport.activeMetamodels(dataRepository)) {
            var recommendationState = recommendationStates.isPresent() ? recommendationStates.get().getRecommendationState(metamodel) : null;
            if (recommendationState != null) {
                for (RecommendedInstance instance : recommendationState.getRecommendedInstances()) {
                    Confidence confidence = instance.getConfidenceCopy();
                    if (confidence != null) {
                        String key = "instance " + instance.getId();
                        rows.merge(key, claimsRow(key, confidence), (first, second) -> first.equals(second) ? first : first + " / " + second);
                    }
                }
            }
            var connectionState = connectionStates.isPresent() ? connectionStates.get().getConnectionState(metamodel) : null;
            if (connectionState != null) {
                String type = metamodel.isArchitectureModel() ? "RECOMMENDATION_ARCHITECTURE" : "RECOMMENDATION_CODE";
                for (TraceLink<RecommendedInstance, ModelEntity> link : connectionState.getInstanceLinks()) {
                    if (link instanceof RecommendationModelTraceLink recommendationLink) {
                        String key = "link " + key(link.getFirstEndpoint().getId(), modelKey(link.getSecondEndpoint()), type);
                        rows.merge(key, claimsRow(key, recommendationLink.getConfidenceCopy()), (first, second) -> first.equals(second) ?
                                first :
                                first + " / " + second);
                    }
                }
            }
        }
        return new ArrayList<>(rows.values());
    }

    private static String claimsRow(String key, Confidence confidence) {
        List<String> claimants = new ArrayList<>();
        List<String> values = new ArrayList<>();
        List<String> methods = new ArrayList<>();
        for (Triple<Claimant, Double, String> claim : confidence.getClaims()) {
            claimants.add(claim.first().getClass().getName());
            values.add(Double.toString(claim.second()));
            methods.add(claim.third());
        }
        return claimsRow(key, confidence.getAggregationFunction().name(), claimants, values, methods);
    }

    private static String claimsRow(String key, @Nullable String aggregationFunction, List<String> claimants, List<String> values, List<String> methods) {
        return key + " function=" + aggregationFunction + " claimants=" + claimants + " values=" + values + " methods=" + methods;
    }

    /**
     * Describes the {@code RecommendedInstance} nodes and the recommendation {@code TRACES_TO} relationships of an exported graph in the form of
     * {@link #expectedClaims(DataRepository)}.
     */
    private static List<String> exportedClaims(PersistenceTestSupport.ExportedGraph graph) {
        Map<String, String> rows = new TreeMap<>();
        Map<String, String> ardocoIdByNode = new HashMap<>();
        for (JsonNode node : graph.nodes()) {
            JsonNode properties = node.get("properties");
            ardocoIdByNode.put(node.get("id").asText(), textOrNull(properties, "ardocoId"));
            if (node.get("labels").toString().contains("\"RecommendedInstance\"")) {
                String key = "instance " + textOrNull(properties, "ardocoId");
                rows.merge(key, exportedClaimsRow(key, properties), (first, second) -> first + " / " + second);
            }
        }
        for (JsonNode relationship : graph.relationships()) {
            JsonNode properties = relationship.get("properties");
            String type = textOrNull(properties, "traceLinkType");
            if ("TRACES_TO".equals(relationship.get("type").asText()) && type != null && type.startsWith("RECOMMENDATION_")) {
                String key = "link " + key(ardocoIdByNode.get(relationship.get("startNodeId").asText()), ardocoIdByNode.get(relationship.get("endNodeId")
                        .asText()), type);
                rows.merge(key, exportedClaimsRow(key, properties), (first, second) -> first + " / " + second);
            }
        }
        return new ArrayList<>(rows.values());
    }

    private static String exportedClaimsRow(String key, JsonNode properties) {
        List<String> values = new ArrayList<>();
        for (String value : textList(properties, "claimValues")) {
            values.add(Double.toString(Double.parseDouble(value)));
        }
        return claimsRow(key, textOrNull(properties, "aggregationFunction"), textList(properties, "claimants"), values, textList(properties, "claimMethods"));
    }

    private static List<String> textList(JsonNode properties, String key) {
        List<String> texts = new ArrayList<>();
        JsonNode values = properties.get(key);
        if (values != null) {
            for (JsonNode value : values) {
                texts.add(value.asText());
            }
        }
        return texts;
    }

    private static String mappingRow(@Nullable String id, List<String> nameMappingIds, List<String> typeMappingIds) {
        return id + " names=" + nameMappingIds + " types=" + typeMappingIds;
    }

    private static List<CodeModel> codeModels(DataRepository dataRepository) {
        List<CodeModel> codeModels = new ArrayList<>();
        var modelStates = dataRepository.getData(ModelStates.ID, ModelStates.class);
        if (modelStates.isPresent()) {
            for (Metamodel metamodel : modelStates.get().getMetamodels()) {
                if (metamodel.isCodeModel() && modelStates.get().getModel(metamodel) instanceof CodeModel codeModel) {
                    codeModels.add(codeModel);
                }
            }
        }
        return codeModels;
    }

    private static String textOrNull(JsonNode properties, String key) {
        JsonNode value = properties.get(key);
        return value == null || value.isNull() ? null : value.asText();
    }

    private record FixedCensus(long nodeCount, long relationshipCount, long codeItemCount) {
    }

    private record Case(String project, String pipelineName, BiFunction<ImmutableSortedMap<String, String>, File, ArdocoRunner> runnerFactory,
                        Set<String> forbiddenLabels, Set<String> requiredLabels, Map<String, String> fileRowChecksRaw,
                        Map<String, Integer> fixedTraceLinkCounts, FixedCensus fixedCensus) {

        String name() {
            return project + "-" + pipelineName;
        }

        Map<String, String> fileRowChecksByType() {
            Map<String, String> resolved = new LinkedHashMap<>();
            for (var entry : fileRowChecksRaw.entrySet()) {
                resolved.put(String.format(entry.getKey(), project), entry.getValue());
            }
            return resolved;
        }

        @Override
        public String toString() {
            return name();
        }
    }
}
