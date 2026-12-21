/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import java.io.File;
import java.io.FileNotFoundException;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.Neo4jContainer;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.execution.CodeRunnerBaseTest;
import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.DockerCheck;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.Neo4jPersistenceHandler;
import edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema.util.PersistenceTestSupport;
import edu.stanford.nlp.pipeline.StanfordCoreNLP;

/**
 * Base class for TLR persistence integration tests.
 *
 * <h2>Which Neo4j the tests use</h2>
 * Selected with {@code -Dardoco.neo4j.testDatabase=container|local}:
 * <ul>
 * <li>{@code container} (default): an isolated, throw-away Neo4j started via Testcontainers (Docker must be running). The tests never touch
 * a local database, so a graph kept in Neo4j Desktop is safe.</li>
 * <li>{@code local}: Neo4j Desktop at {@code bolt://127.0.0.1:7687} (user {@value #NEO4J_USER}, password {@code NEO4J_PASSWORD} of this class), for
 * inspecting the graph in Neo4j Browser during a pause. To protect a kept graph, a test refuses to start if this database is not empty,
 * unless {@code -Dardoco.neo4j.allowWipe=true} is set; a test that refused to start never clears the database.</li>
 * </ul>
 *
 * <h2>Data lifetime: pause then clear</h2>
 * Pipeline data is <em>not</em> left in Neo4j permanently. In the default container mode each test also starts from an empty database: with
 * container reuse switched on, the container can still hold the nodes of a test JVM that was stopped before its clean-up ran.
 * <ol>
 * <li>During the test, {@link #pauseForNeo4jInspection()} may sleep so you can open
 * Neo4j Browser ({@value #NEO4J_BROWSER}) and inspect the graph.</li>
 * <li>After the test method returns, {@link #clearNeo4jAfterTest()} runs
 * ({@code @AfterEach}) and deletes all nodes/relationships.</li>
 * </ol>
 *
 * <h2>Pausing under Maven Surefire</h2>
 * {@code System.in.read()} does <em>not</em> work under Surefire (stdin is not interactive).
 * Use {@link #pauseForNeo4jInspection()} with {@code -Dardoco.neo4j.pauseSeconds=N} instead.
 *
 * @see TraceLinkPersistenceTest
 * @see TextStateRecommendationPersistenceTest
 */
@SpringBootTest(classes = edu.kit.kastel.mcse.ardoco.core.neo4jschema.Neo4jPersistenceContext.class, properties = {
        "spring.data.neo4j.repositories.type=imperative", "ardoco.persistence.neo4j.enabled=true", "spring.neo4j.pool.metrics-enabled=false" })
public abstract class AbstractPersistenceTest extends CodeRunnerBaseTest {

    /** Neo4j Browser (HTTP): open this in a browser to inspect the graph during a pause. */
    protected static final String NEO4J_BROWSER = "http://localhost:7474";

    /** Neo4j image of the Testcontainers database. */
    private static final String NEO4J_IMAGE = "neo4j:5.26.28";

    private static final Logger logger = LoggerFactory.getLogger(AbstractPersistenceTest.class);

    protected static final String NEO4J_USER = "neo4j";
    protected static final String NEO4J_PASSWORD = "password123";

    /**
     * System property that enables a timed pause after pipeline runs.
     * Default {@code 0} = no pause (CI / normal local runs stay fast).
     */
    protected static final String PAUSE_SECONDS_PROPERTY = "ardoco.neo4j.pauseSeconds";

    /** System property selecting the test database: {@code container} (default) or {@code local}. */
    protected static final String TEST_DATABASE_PROPERTY = "ardoco.neo4j.testDatabase";

    /** System property that allows tests to clear a non-empty local database. */
    protected static final String ALLOW_WIPE_PROPERTY = "ardoco.neo4j.allowWipe";

    /** What the message of the Docker check offers instead of starting Docker: the local database. */
    static final String LOCAL_DATABASE_ALTERNATIVE = "run the tests against a local Neo4j at bolt://127.0.0.1:7687 with -D" + TEST_DATABASE_PROPERTY + "=local";

    private static final boolean USE_LOCAL_NEO4J = "local".equalsIgnoreCase(System.getProperty(TEST_DATABASE_PROPERTY, "container"));

    /** Isolated Neo4j for the default mode; {@code null} when the local database is used. Same image as the neo4j-schema tests. */
    private static final Neo4jContainer<?> NEO4J_CONTAINER = USE_LOCAL_NEO4J ? null : startContainer();

    /**
     * Used by {@link #clearNeo4jAfterTest()} to wipe the graph after each test.
     * Data remains available only until that teardown, i.e. through any in-test pause.
     */
    @Autowired
    private Neo4jPersistenceHandler neo4jPersistenceHandler;

    @Autowired
    protected Neo4jClient neo4jClient;

    /**
     * Wires Spring Data Neo4j to the selected test database: the Testcontainers instance (default) or the local Desktop instance. For the local
     * instance, {@code 127.0.0.1} is used instead of {@code localhost} (Windows IPv6 quirks).
     */
    @DynamicPropertySource
    static void neo4jProperties(DynamicPropertyRegistry registry) {
        if (USE_LOCAL_NEO4J) {
            registry.add("spring.neo4j.uri", () -> "bolt://127.0.0.1:7687");
            registry.add("spring.neo4j.authentication.username", () -> NEO4J_USER);
            registry.add("spring.neo4j.authentication.password", () -> NEO4J_PASSWORD);
        } else {
            registry.add("spring.neo4j.uri", NEO4J_CONTAINER::getBoltUrl);
            registry.add("spring.neo4j.authentication.username", () -> "neo4j");
            registry.add("spring.neo4j.authentication.password", NEO4J_CONTAINER::getAdminPassword);
        }
    }

    private static Neo4jContainer<?> startContainer() {
        DockerCheck.requireDocker(LOCAL_DATABASE_ALTERNATIVE);
        Neo4jContainer<?> container = new Neo4jContainer<>(NEO4J_IMAGE).withReuse(true);
        container.start();
        return container;
    }

    /** {@return the password of the database the tests use} */
    protected static String neo4jPassword() {
        return USE_LOCAL_NEO4J ? NEO4J_PASSWORD : NEO4J_CONTAINER.getAdminPassword();
    }

    /** {@return the Bolt URL of the database the tests use} */
    protected static String neo4jBoltUrl() {
        return USE_LOCAL_NEO4J ? "bolt://127.0.0.1:7687" : NEO4J_CONTAINER.getBoltUrl();
    }

    private static StanfordCoreNLP pipeline;

    /** True once this test may clear the database (container mode, or a local database that was empty or explicitly allowed). */
    private boolean graphOwnedByTest = false;

    @BeforeEach
    void setUp() {
        if (USE_LOCAL_NEO4J && !Boolean.getBoolean(ALLOW_WIPE_PROPERTY)) {
            long existingNodes = countAllNodes();
            if (existingNodes > 0) {
                throw new IllegalStateException(
                        "Local Neo4j at bolt://127.0.0.1:7687 already contains " + existingNodes + " nodes. The tests would delete them. Use the default -D" + TEST_DATABASE_PROPERTY + "=container, empty the database, or set -D" + ALLOW_WIPE_PROPERTY + "=true.");
            }
        }
        graphOwnedByTest = true;
        if (!USE_LOCAL_NEO4J) {
            clearNeo4jGraph();
        }
        PersistenceBridge.setHandler(neo4jPersistenceHandler);
    }

    /**
     * Deletes all Neo4j nodes and relationships after each test method.
     *
     * <p>JUnit order: test body (including {@link #pauseForNeo4jInspection()}) finishes
     * first, then this runs. So Browser inspection during the pause still sees data;
     * once the pause ends and assertions complete, the DB is emptied and nothing from
     * the test run is left behind.
     */
    @AfterEach
    void clearNeo4jAfterTest() {
        try {
            if (!graphOwnedByTest) {
                return;
            }
            clearNeo4jGraph();
        } finally {
            PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", "memory"));
        }
    }

    protected void clearNeo4jGraph() {
        if (!graphOwnedByTest) {
            throw new IllegalStateException("Refusing to clear a database this test does not own");
        }
        neo4jPersistenceHandler.deleteAllData();
    }

    private long countAllNodes() {
        return neo4jClient.query("MATCH (n) RETURN count(n) AS c").fetch().one().map(row -> ((Number) row.get("c")).longValue()).orElse(0L);
    }

    /**
     * Optional timed pause so you can inspect Neo4j Browser while the JVM is still up
     * and <em>before</em> {@link #clearNeo4jAfterTest()} wipes the graph.
     *
     * <p><b>Why not {@code System.in.read()}?</b> Maven Surefire does not attach an
     * interactive console; stdin typically hits EOF immediately, so Enter-to-continue
     * never blocks.
     *
     * <p><b>Usage (PowerShell; quote each {@code -D} argument):</b>
     * <pre>{@code
     * mvn -pl tlr/tests-tlr -am test `
     *   "-Dtest=TraceLinkPersistenceTest#testSwattrPipelineWithNeo4j" `
     *   "-Dsurefire.failIfNoSpecifiedTests=false" `
     *   "-Dflatten.skip=true" `
     *   "-Dardoco.neo4j.pauseSeconds=300"
     * }</pre>
     * That example pauses for 5 minutes after the pipeline writes to Neo4j.
     * When the pause ends, the test finishes and {@code @AfterEach} clears the DB.
     * Omit the property (or set it to {@code 0}) for a normal non-pausing run
     * (data is still cleared immediately after the test).
     *
     * <p>Alternative: run the test from the IDE and set a breakpoint after {@code runner.run()}.
     *
     * <p>The sleep is the intended opt-in pause: by default the property is {@code 0} and the test does not sleep.
     */
    @SuppressWarnings("java:S2925") // the opt-in inspection pause sleeps on purpose
    protected static void pauseForNeo4jInspection() {
        long seconds;
        try {
            seconds = Long.parseLong(System.getProperty(PAUSE_SECONDS_PROPERTY, "0"));
        } catch (NumberFormatException ex) {
            return;
        }

        if (seconds <= 0) {
            return;
        }

        logger.info("Pausing {} s for Neo4j inspection, uri {}, username {}; the graph is cleared after the test", seconds, neo4jBoltUrl(), NEO4J_USER);

        try {
            Thread.sleep(seconds * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected ImmutableSortedMap<String, String> getConfigsWithMemoryStorage() {
        return getConfigsWithStorage(false);
    }

    protected ImmutableSortedMap<String, String> getConfigsWithNeo4jStorage() {
        return getConfigsWithStorage(true);
    }

    protected ImmutableSortedMap<String, String> getConfigsWithStorage(boolean neo4jStorage) {
        ImmutableSortedMap<String, String> configs = ConfigurationHelper.loadAdditionalConfigs(new File(additionalConfigs));
        MutableSortedMap<String, String> result = SortedMaps.mutable.empty();
        result.putAll(configs.toSortedMap());
        result.put("PersistenceBridge::storage", neo4jStorage ? "knowledgegraph" : "memory");
        return result.toImmutable();
    }

    protected void deleteExportedGraph() {
        File file = new File(outputDir, "knowledgeGraph_" + projectName + ".json");
        if (file.exists() && !file.delete()) {
            throw new IllegalStateException("Could not delete stale knowledge graph export " + file.getAbsolutePath());
        }
    }

    protected PersistenceTestSupport.ExportedGraph readExportedGraph() {
        return PersistenceTestSupport.readExportedGraph(new File(outputDir), projectName);
    }

    protected ImmutableSortedMap<String, String> getInconsistencyConfigsWithStorage(boolean neo4jStorage) throws Exception {
        var resource = getClass().getResource("/teastore/inconsistencyConfig.txt");
        if (resource == null) {
            throw new FileNotFoundException("Could not find config in resources");
        }
        ImmutableSortedMap<String, String> configs = ConfigurationHelper.loadAdditionalConfigs(new File(resource.toURI()));
        MutableSortedMap<String, String> result = configs.toSortedMap();
        result.put("PersistenceBridge::storage", neo4jStorage ? "knowledgegraph" : "memory");
        return result.toImmutable();
    }

    /**
     * Architecture/code model items must carry {@code :Traceable} so link writes can use {@code traceable_id_idx}.
     */
    protected long countModelItemsMissingTraceableLabel() {
        return neo4jClient.query("""
                MATCH (n)
                WHERE (n:ArchitectureItem OR n:CodeItem) AND NOT n:Traceable
                RETURN count(n) AS c
                """).fetch().one().map(row -> ((Number) row.get("c")).longValue()).orElse(0L);
    }

    protected long countNodesWithLabel(String label) {
        return neo4jClient.query("MATCH (n:" + label + ") RETURN count(n) AS c").fetch().one().map(row -> ((Number) row.get("c")).longValue()).orElse(0L);
    }

    protected long countRelationshipsWithType(String relationshipType) {
        return neo4jClient.query("MATCH ()-[r:" + relationshipType + "]->() RETURN count(r) AS c")
                .fetch()
                .one()
                .map(row -> ((Number) row.get("c")).longValue())
                .orElse(0L);
    }

    protected StanfordCoreNLP getNLP() {
        if (pipeline == null) {
            java.util.Properties props = new java.util.Properties();
            props.setProperty("ner.useSUTime", "false");
            props.setProperty("annotators", "tokenize,ssplit,pos,lemma,ner,parse,depparse");
            pipeline = new StanfordCoreNLP(props);
        }
        return pipeline;
    }
}
