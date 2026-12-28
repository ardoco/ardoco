/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.tests;

import java.io.File;
import java.io.IOException;
import java.io.Serial;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.List;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.id.execution.runner.ArchitecturalStylePatternInconsistencyDetection;
import edu.kit.kastel.mcse.ardoco.id.execution.runner.ArtemisInconsistencyDetection;
import edu.kit.kastel.mcse.ardoco.id.execution.runner.ProgrammingLanguageInconsistencyDetection;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.CodeConfiguration;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;

/**
 * The inconsistency-detection runners must apply their persistence configuration before they record the persistence settings for the run-time
 * check in {@code Ardoco.run()}, and the set-up without an output directory must apply it as well. Uses a stub handler, so no Neo4j database is
 * involved, and no language model is called: the runs stop at the first database write, before the first pipeline step.
 */
class InconsistencyDetectionSetUpOrderTest {

    private static final ImmutableSortedMap<String, String> KNOWLEDGE_GRAPH_CONFIGURATION = SortedMaps.immutable.with("PersistenceBridge::storage",
            "knowledgegraph");
    private static final String OPENAI_API_KEY = "OPENAI_API_KEY";
    private static final String PLACEHOLDER_API_KEY = "placeholder-key-no-request-is-sent";

    @TempDir
    private File directory;

    private File inputText;
    private File outputDirectory;
    private CodeConfiguration codeConfiguration;

    @BeforeEach
    void setUp() throws IOException {
        PersistenceBridge.setHandler(sentinelHandler());
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
        Assertions.assertFalse(PersistenceBridge.isKnowledgeGraphStorage());

        inputText = new File(directory, "input.txt");
        Files.writeString(inputText.toPath(), "The client is written in Java and calls the server.");
        outputDirectory = new File(directory, "out");
        Assertions.assertTrue(outputDirectory.mkdirs());
        File codeModel = new File(directory, "code.acm");
        Files.writeString(codeModel.toPath(), "{}");
        codeConfiguration = new CodeConfiguration(codeModel, CodeConfiguration.CodeConfigurationType.ACM_FILE);
    }

    @AfterEach
    void resetPersistence() {
        PersistenceBridge.clearHandler();
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.empty());
    }

    @Test
    @DisplayName("An Artemis inconsistency-detection runner set up with storage=knowledgegraph passes the settings check and reaches the first database write")
    void artemisRunnerReachesTheFirstDatabaseWrite() {
        ArtemisInconsistencyDetection runner = new ArtemisInconsistencyDetection("artemis-inconsistency-set-up-order");
        runner.setUp(inputText, null, null, KNOWLEDGE_GRAPH_CONFIGURATION, outputDirectory, LargeLanguageModel.GPT_4_O, List.of());

        assertKnowledgeGraphRunReachesTheFirstDatabaseWrite(runner);
    }

    @Test
    @DisplayName("An Artemis inconsistency-detection runner set up without an output directory applies storage=knowledgegraph")
    void artemisRunnerWithoutOutputDirectoryAppliesTheStorage() {
        new ArtemisInconsistencyDetection("artemis-inconsistency-without-output-directory").setUp(inputText, null, null, KNOWLEDGE_GRAPH_CONFIGURATION,
                LargeLanguageModel.GPT_4_O, List.of());

        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
    }

    @Test
    @DisplayName("A programming-language inconsistency-detection runner set up with storage=knowledgegraph passes the settings check and reaches the first database write")
    void programmingLanguageRunnerReachesTheFirstDatabaseWrite() {
        ProgrammingLanguageInconsistencyDetection runner = new ProgrammingLanguageInconsistencyDetection("programming-language-set-up-order");
        withPlaceholderApiKey(() -> runner.setUp(inputText, codeConfiguration, KNOWLEDGE_GRAPH_CONFIGURATION, outputDirectory, LargeLanguageModel.GPT_4_O,
                LargeLanguageModel.GPT_4_O));

        assertKnowledgeGraphRunReachesTheFirstDatabaseWrite(runner);
    }

    @Test
    @DisplayName("A programming-language inconsistency-detection runner set up without an output directory applies storage=knowledgegraph")
    void programmingLanguageRunnerWithoutOutputDirectoryAppliesTheStorage() {
        ProgrammingLanguageInconsistencyDetection runner = new ProgrammingLanguageInconsistencyDetection("programming-language-without-output-directory");
        withPlaceholderApiKey(() -> runner.setUp(inputText, codeConfiguration, KNOWLEDGE_GRAPH_CONFIGURATION, LargeLanguageModel.GPT_4_O,
                LargeLanguageModel.GPT_4_O));

        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
    }

    @Test
    @DisplayName("An architectural style and pattern inconsistency-detection runner set up with storage=knowledgegraph passes the settings check and reaches the first database write")
    void architecturalStylePatternRunnerReachesTheFirstDatabaseWrite() {
        ArchitecturalStylePatternInconsistencyDetection runner = new ArchitecturalStylePatternInconsistencyDetection("style-pattern-set-up-order");
        withPlaceholderApiKey(() -> runner.setUp(inputText, codeConfiguration, KNOWLEDGE_GRAPH_CONFIGURATION, outputDirectory, LargeLanguageModel.GPT_4_O,
                LargeLanguageModel.GPT_4_O));

        assertKnowledgeGraphRunReachesTheFirstDatabaseWrite(runner);
    }

    @Test
    @DisplayName("An architectural style and pattern inconsistency-detection runner set up without an output directory applies storage=knowledgegraph")
    void architecturalStylePatternRunnerWithoutOutputDirectoryAppliesTheStorage() {
        ArchitecturalStylePatternInconsistencyDetection runner = new ArchitecturalStylePatternInconsistencyDetection("style-pattern-without-output-directory");
        withPlaceholderApiKey(() -> runner.setUp(inputText, codeConfiguration, KNOWLEDGE_GRAPH_CONFIGURATION, LargeLanguageModel.GPT_4_O,
                LargeLanguageModel.GPT_4_O));

        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
    }

    /**
     * The code runners build the client of their validation model in the set-up, which needs an API key. The placeholder key lets the set-up
     * build the client; no request is sent, because the run stops at the first database write.
     */
    private static void withPlaceholderApiKey(Runnable setUp) {
        try (MockedStatic<Environment> ignored = Mockito.mockStatic(Environment.class, invocation -> invocation.getArguments().length == 1 && OPENAI_API_KEY
                .equals(invocation.getArgument(0)) ? PLACEHOLDER_API_KEY : invocation.callRealMethod())) {
            setUp.run();
        }
    }

    private static void assertKnowledgeGraphRunReachesTheFirstDatabaseWrite(ArdocoRunner runner) {
        Assertions.assertTrue(PersistenceBridge.isKnowledgeGraphStorage());
        Assertions.assertThrows(SentinelException.class, runner::run);
    }

    private static PersistenceHandler sentinelHandler() {
        return (PersistenceHandler) Proxy.newProxyInstance(PersistenceHandler.class.getClassLoader(), new Class<?>[] { PersistenceHandler.class }, (proxy,
                method, args) -> {
            if ("saveRunMetadataStart".equals(method.getName())) {
                throw new SentinelException();
            }
            if (method.getReturnType() == PersistenceHandler.DatabaseContents.class) {
                return new PersistenceHandler.DatabaseContents(0, false);
            }
            return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
        });
    }

    private static final class SentinelException extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;

        SentinelException() {
            super("first database write reached");
        }
    }
}
