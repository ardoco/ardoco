/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.tests.integration;

import static edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.InconsistencyDetectionEvaluationUtil.logExtendedResultsWithExpected;
import static edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.InconsistencyDetectionEvaluationUtil.logResults;

import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Stream;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.MutableList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.ArchitecturalStylePatternInconsistencyDetectionEvaluation;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.ArchitecturalStylePatternInconsistencyDetectionTask;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingConfiguration;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingPlatform;
import edu.kit.kastel.mcse.ardoco.metrics.ClassificationMetricsCalculator;
import edu.kit.kastel.mcse.ardoco.metrics.result.AggregationType;
import edu.kit.kastel.mcse.ardoco.metrics.result.SingleClassificationResult;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.CodeConfiguration;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;

@Disabled("Only for manual execution")
class ArchitecturalStylePatternInconsistencyDetectionEvaluationIT {

    private static final Logger logger = LoggerFactory.getLogger(ArchitecturalStylePatternInconsistencyDetectionEvaluationIT.class);

    private static final LargeLanguageModel LLM = LargeLanguageModel.GPT_5_5;
    private static final LargeLanguageModel VALIDATION_AGENT_LLM = LargeLanguageModel.GPT_5_4_MINI;
    private static final int NUMBER_OF_RUNS = 5;

    private static Stream<Arguments> projectsXCodeConfigurationTypes() {
        return Arrays.stream(ArchitecturalStylePatternInconsistencyDetectionTask.values())
                .flatMap(task -> Arrays.stream(CodeConfiguration.CodeConfigurationType.values())
                        .map(configurationType -> Arguments.of(task, configurationType)));
    }

    @DisabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate architectural style/pattern inconsistency detection")
    @ParameterizedTest(name = "Evaluating architectural style/pattern inconsistency detection for {0} with {1}")
    @MethodSource("projectsXCodeConfigurationTypes")
    void architecturalStylePatternInconsistencyDetectionIT(ArchitecturalStylePatternInconsistencyDetectionTask task,
            CodeConfiguration.CodeConfigurationType configurationType) {
        var evaluation = new ArchitecturalStylePatternInconsistencyDetectionEvaluation(task, LLM, VALIDATION_AGENT_LLM, createEmbeddingConfiguration());

        SingleClassificationResult<String> result = evaluation.runInconsistencyDetectionEvaluation(configurationType);

        Assertions.assertNotNull(result);
        logExtendedResultsWithExpected(logger, task.getEvaluationProject().name() + " architectural style/pattern ID", result, task.getExpectedResults());
    }

    @EnabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate architectural style/pattern inconsistency detection Multi")
    @ParameterizedTest(name = "Evaluating architectural style/pattern inconsistency detection Multi for {0} with {1}")
    @MethodSource("projectsXCodeConfigurationTypes")
    void architecturalStylePatternInconsistencyDetectionMultiIT(ArchitecturalStylePatternInconsistencyDetectionTask task,
            CodeConfiguration.CodeConfigurationType configurationType) {
        logger.warn("Currently, multiple-runs evaluation is not meaningful if the LLM is cached.");

        var evaluation = new ArchitecturalStylePatternInconsistencyDetectionEvaluation(task, LLM, VALIDATION_AGENT_LLM, createEmbeddingConfiguration());
        String name = task.getEvaluationProject().name() + " " + configurationType + " architectural style/pattern ID";

        MutableList<SingleClassificationResult<String>> results = Lists.mutable.empty();
        for (int i = 0; i < NUMBER_OF_RUNS; i++) {
            logger.info("Eval run {}/{} [{},{},{}]", i + 1, NUMBER_OF_RUNS, task, configurationType, LLM);
            SingleClassificationResult<String> result = evaluation.runInconsistencyDetectionEvaluation(configurationType);
            Assertions.assertNotNull(result);
            logExtendedResultsWithExpected(logger, name + " (run " + (i + 1) + ")", result, task.getExpectedResults());
            results.add(result);
        }

        var macroAverageResult = ClassificationMetricsCalculator.getInstance()
                .calculateAverages(results, Collections.nCopies(results.size(), 1))
                .asList()
                .stream()
                .filter(it -> it.getType() == AggregationType.MACRO_AVERAGE)
                .findFirst()
                .orElseThrow();
        logResults(logger, name + " Multi (" + NUMBER_OF_RUNS + " runs)", macroAverageResult);
    }

    @DisabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate architectural style/pattern NER")
    @ParameterizedTest(name = "Evaluating architectural style/pattern NER for {0}")
    @EnumSource(ArchitecturalStylePatternInconsistencyDetectionTask.class)
    void architecturalStylePatternNerIT(ArchitecturalStylePatternInconsistencyDetectionTask task) {
        var evaluation = new ArchitecturalStylePatternInconsistencyDetectionEvaluation(task, LLM, VALIDATION_AGENT_LLM, createEmbeddingConfiguration());

        SingleClassificationResult<String> result = evaluation.runNerEvaluation();

        Assertions.assertNotNull(result);
        logExtendedResultsWithExpected(logger, task.getEvaluationProject().name() + " architectural style/pattern NER", result, task.getExpectedResults());
    }

    @EnabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate architectural style/pattern NER Multi")
    @ParameterizedTest(name = "Evaluating architectural style/pattern NER Multi for {0}")
    @EnumSource(ArchitecturalStylePatternInconsistencyDetectionTask.class)
    void architecturalStylePatternNerMultiIT(ArchitecturalStylePatternInconsistencyDetectionTask task) {
        logger.warn("Currently, multiple-runs evaluation is not meaningful if the LLM is cached.");

        var evaluation = new ArchitecturalStylePatternInconsistencyDetectionEvaluation(task, LLM, VALIDATION_AGENT_LLM, createEmbeddingConfiguration());
        String name = task.getEvaluationProject().name() + " architectural style/pattern NER";

        MutableList<SingleClassificationResult<String>> results = Lists.mutable.empty();
        for (int i = 0; i < NUMBER_OF_RUNS; i++) {
            logger.info("NER eval run {}/{} [{},{}]", i + 1, NUMBER_OF_RUNS, task, LLM);
            SingleClassificationResult<String> result = evaluation.runNerEvaluation();
            Assertions.assertNotNull(result);
            logExtendedResultsWithExpected(logger, name + " (run " + (i + 1) + ")", result, task.getExpectedResults());
            results.add(result);
        }

        Assertions.assertNotNull(results);
        var metrics = ClassificationMetricsCalculator.getInstance();
        var macroAveragedResults = metrics.calculateAverages(results, null)
                .asList()
                .stream()
                .filter(it -> it.getType() == AggregationType.MACRO_AVERAGE)
                .findFirst()
                .orElseThrow();
        logExtendedResultsWithExpected(logger, this, task.getEvaluationProject().name() + " architectural style/pattern NER Multi", macroAveragedResults, task
                .getExpectedResults());
    }

    @DisabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate architectural style/pattern inconsistency detection extended")
    @ParameterizedTest(name = "Evaluating architectural style/pattern inconsistency detection extended for {0} with {1}")
    @MethodSource("projectsXCodeConfigurationTypes")
    void architecturalStylePatternInconsistencyDetectionExtendedIT(ArchitecturalStylePatternInconsistencyDetectionTask task,
            CodeConfiguration.CodeConfigurationType configurationType) {
        var evaluation = new ArchitecturalStylePatternInconsistencyDetectionEvaluation(task, LLM, VALIDATION_AGENT_LLM, createEmbeddingConfiguration());

        var results = evaluation.runInconsistencyDetectionExtendedEvaluation(configurationType);

        Assertions.assertNotNull(results);
        var metrics = ClassificationMetricsCalculator.getInstance();
        var weightedAverageResult = metrics.calculateAverages(results.castToList(), null)
                .asList()
                .stream()
                .filter(it -> it.getType() == AggregationType.WEIGHTED_AVERAGE)
                .findFirst()
                .orElseThrow();
        logExtendedResultsWithExpected(logger, this, task.getEvaluationProject().name() + " architectural style/pattern ID extended", weightedAverageResult,
                task.getExpectedResults());
    }

    private static EmbeddingConfiguration createEmbeddingConfiguration() {
        return EmbeddingConfiguration.builder(EmbeddingPlatform.OPENAI).modelName("text-embedding-3-large").environment(Environment::getEnv).build();
    }
}
