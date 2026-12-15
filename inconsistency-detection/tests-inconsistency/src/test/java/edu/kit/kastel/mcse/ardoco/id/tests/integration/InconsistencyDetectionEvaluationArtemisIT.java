/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.tests.integration;

import static edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.InconsistencyDetectionEvaluationUtil.*;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.ImmutableMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.tests.eval.ExpectedResults;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.ArtemisInconsistencyEvaluationConfiguration;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.ArtemisInconsistencyEvaluationWriter;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evalruns.ArtemisEvaluationRun;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evaluators.ArtemisInconsistencyEvaluator;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evaluators.ClassArtemisInconsistencyEvaluator;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evaluators.ComponentArtemisInconsistencyEvaluator;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evaluators.DatafileArtemisInconsistencyEvaluator;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.runproducer.ArtemisInconsistencyRunProducer;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.runproducer.ClassHoldBackArtemisInconsistencyRunProducer;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.runproducer.ComponentHoldBackArtemisInconsistencyRunProducer;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.runproducer.DatafileExtendedArtemisInconsistencyRunProducer;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.runproducer.SingleArtemisInconsistencyRunProducer;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.ArtemisInconsistencyTask;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.ClassArtemisInconsistencyTask;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.ComponentArtemisInconsistencyTask;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.DatafileArtemisInconsistencyTask;
import edu.kit.kastel.mcse.ardoco.metrics.ClassificationMetricsCalculator;
import edu.kit.kastel.mcse.ardoco.metrics.result.AggregationType;
import edu.kit.kastel.mcse.ardoco.metrics.result.SingleClassificationResult;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;

/**
 * Integration test that evaluates inconsistency detection based on ArTEMiS.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@Disabled("Only for manual execution")
class InconsistencyDetectionEvaluationArtemisIT {
    private static final Logger logger = LoggerFactory.getLogger(InconsistencyDetectionEvaluationArtemisIT.class);

    private static final LargeLanguageModel LLM = LargeLanguageModel.GPT_5_5;
    private static final int NUMBER_OF_RUNS = 5;

    @DisplayName("Evaluate ArTEMiS Component MEAT inconsistency detection")
    @ParameterizedTest(name = "Evaluating ArTEMiS Component MEAT for {0}")
    @EnumSource(ComponentArtemisInconsistencyTask.class)
    @Order(1)
    void componentMeatInconsistencyIT(ComponentArtemisInconsistencyTask project) {
        var configuration = ArtemisInconsistencyEvaluationConfiguration.component();
        var producer = new SingleArtemisInconsistencyRunProducer<ComponentArtemisInconsistencyTask>(LLM, configuration);

        runMeatEvaluation(project, configuration, producer, new ComponentArtemisInconsistencyEvaluator());
    }

    @EnabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate ArTEMiS Component MEAT inconsistency detection Multi")
    @ParameterizedTest(name = "Evaluating ArTEMiS Component MEAT Multi for {0}")
    @EnumSource(ComponentArtemisInconsistencyTask.class)
    @Order(7)
    void componentMeatMultiInconsistencyIT(ComponentArtemisInconsistencyTask project) {
        logger.warn("Multiple-runs evaluation is not meaningful if the LLM is cached.");

        var configuration = ArtemisInconsistencyEvaluationConfiguration.component();
        var producer = new SingleArtemisInconsistencyRunProducer<ComponentArtemisInconsistencyTask>(LLM, configuration);
        var evaluator = new ComponentArtemisInconsistencyEvaluator();
        String name = project.getEvaluationProject().name() + " " + configuration.name() + " MEAT";

        MutableList<SingleClassificationResult<String>> results = Lists.mutable.empty();
        for (int i = 0; i < NUMBER_OF_RUNS; i++) {
            logger.info("Eval run {}/{} [{},{}]", i + 1, NUMBER_OF_RUNS, project, LLM);
            ArdocoResult baseRun = producer.produceBaseRun(project);
            Assertions.assertNotNull(baseRun, "Base run must not be null");

            SingleClassificationResult<String> result = evaluator.evaluateMeat(project, baseRun);
            Assertions.assertNotNull(result);
            logExtendedResultsWithExpected(logger, name + " (run " + (i + 1) + ")", result, project.getExpectedResults());
            results.add(result);
        }

        var macroAverageResult = ClassificationMetricsCalculator.getInstance()
                .calculateAverages(results, java.util.Collections.nCopies(results.size(), 1))
                .asList()
                .stream()
                .filter(it -> it.getType() == AggregationType.MACRO_AVERAGE)
                .findFirst()
                .orElseThrow();
        logResults(logger, name + " Multi (" + NUMBER_OF_RUNS + " runs)", macroAverageResult);
    }

    @DisplayName("Evaluate ArTEMiS Component TEAM inconsistency detection")
    @ParameterizedTest(name = "Evaluating ArTEMiS Component TEAM for {0}")
    @EnumSource(ComponentArtemisInconsistencyTask.class)
    @Order(2)
    void componentTeamInconsistencyIT(ComponentArtemisInconsistencyTask project) {
        var configuration = ArtemisInconsistencyEvaluationConfiguration.component();
        var producer = new ComponentHoldBackArtemisInconsistencyRunProducer(LLM);

        runTeamEvaluation(project, configuration, producer, new ComponentArtemisInconsistencyEvaluator(), "_TEAM");
    }

    @EnabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate ArTEMiS Component TEAM inconsistency detection WITHOUT HOLDBACK MULTI")
    @ParameterizedTest(name = "Evaluating ArTEMiS Component TEAM for {0} WITHOUT HOLDBACK MULTI")
    @EnumSource(ComponentArtemisInconsistencyTask.class)
    @Order(10)
    void componentTeamWoHoldbackMultiInconsistencyIT(ComponentArtemisInconsistencyTask project) {
        logger.warn("Multiple-runs evaluation is not meaningful if the LLM is cached.");
        var configuration = ArtemisInconsistencyEvaluationConfiguration.component();
        var producer = new SingleArtemisInconsistencyRunProducer<ComponentArtemisInconsistencyTask>(LLM, configuration);
        var evaluator = new ComponentArtemisInconsistencyEvaluator();
        String name = project.getEvaluationProject().name() + " " + configuration.name() + "_TEAM without holdback";

        logger.info("Start ArTEMiS TEAM evaluation without holdback for project {} using {}", project.getEvaluationProject().name(), configuration.name());

        MutableList<SingleClassificationResult<String>> results = Lists.mutable.empty();
        for (int i = 0; i < NUMBER_OF_RUNS; i++) {
            logger.info("Eval run {}/{} [{},{}]", i + 1, NUMBER_OF_RUNS, project, LLM);
            ArdocoResult baseRun = producer.produceBaseRun(project);
            Assertions.assertNotNull(baseRun, "Base run must not be null");

            // Nothing is held back, so the gold standard is empty: every detection is a false positive.
            SingleClassificationResult<String> result = evaluator.evaluateTeamWithoutHoldback(project, baseRun);
            logger.info("False positives: {}", result.getFalsePositives());
            Assertions.assertNotNull(result);

            logExtendedResultsWithExpected(logger, name + " (run " + (i + 1) + ")", result, new ExpectedResults(0.1, 0.1, 0.1, 0.1, 0.1, 0.1));
            results.add(result);
        }

        var macroAverageResult = ClassificationMetricsCalculator.getInstance()
                .calculateAverages(results, java.util.Collections.nCopies(results.size(), 1))
                .asList()
                .stream()
                .filter(it -> it.getType() == AggregationType.MACRO_AVERAGE)
                .findFirst()
                .orElseThrow();
        logResults(logger, name + " Multi (" + NUMBER_OF_RUNS + " runs)", macroAverageResult);
    }

    @DisplayName("Evaluate ArTEMiS Class TEAM inconsistency detection")
    @ParameterizedTest(name = "Evaluating ArTEMiS Class TEAM for {0}")
    @EnumSource(ClassArtemisInconsistencyTask.class)
    @Order(3)
    void classTeamInconsistencyIT(ClassArtemisInconsistencyTask project) {
        var configuration = ArtemisInconsistencyEvaluationConfiguration.clazz();
        var producer = new SingleArtemisInconsistencyRunProducer<ClassArtemisInconsistencyTask>(LLM, configuration);

        runTeamEvaluation(project, configuration, producer, new ClassArtemisInconsistencyEvaluator(), "_TEAM");
    }

    @EnabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate ArTEMiS Class TEAM inconsistency detection Multi")
    @ParameterizedTest(name = "Evaluating ArTEMiS Class TEAM Multi for {0}")
    @EnumSource(value = ClassArtemisInconsistencyTask.class, names = { "TEAMMATES" })
    @Order(8)
    void classTeamMultiInconsistencyIT(ClassArtemisInconsistencyTask project) {
        var configuration = ArtemisInconsistencyEvaluationConfiguration.clazz();
        var producer = new SingleArtemisInconsistencyRunProducer<ClassArtemisInconsistencyTask>(LLM, configuration);

        for (int i = 0; i < NUMBER_OF_RUNS; i++) {
            logger.info("Eval run {}/{} [{},{}]", i + 1, NUMBER_OF_RUNS, project, LLM);
            runTeamEvaluation(project, configuration, producer, new ClassArtemisInconsistencyEvaluator(), "_MULTI_TEAM_" + (i + 1));
        }
    }

    @EnabledIfEnvironmentVariable(named = "mutipleRuns", matches = ".*")
    @DisplayName("Evaluate ArTEMiS Datafile TEAM inconsistency detection Multi")
    @ParameterizedTest(name = "Evaluating ArTEMiS Datafile TEAM Multi for {0}")
    @EnumSource(DatafileArtemisInconsistencyTask.class)
    @Order(9)
    void datafileTeamMultiInconsistencyIT(DatafileArtemisInconsistencyTask project) {
        var configuration = ArtemisInconsistencyEvaluationConfiguration.datafile();
        var producer = new SingleArtemisInconsistencyRunProducer<DatafileArtemisInconsistencyTask>(LLM, configuration);

        for (int i = 0; i < NUMBER_OF_RUNS; i++) {
            logger.info("Eval run {}/{} [{},{}]", i + 1, NUMBER_OF_RUNS, project, LLM);
            runTeamEvaluation(project, configuration, producer, new DatafileArtemisInconsistencyEvaluator(), "_MULTI_TEAM_" + (i + 1));
        }
    }

    @DisplayName("Evaluate ArTEMiS Class TEAM inconsistency detection using holdbacks")
    @ParameterizedTest(name = "Evaluating ArTEMiS Class TEAM holdback for {0}")
    @EnumSource(ClassArtemisInconsistencyTask.class)
    @Order(4)
    void classTeamHoldbackInconsistencyIT(ClassArtemisInconsistencyTask project) {
        int numberOfRuns = 20;
        int numberOfHeldBackClassesPerRun = 3;
        long seed = 42L;

        var configuration = ArtemisInconsistencyEvaluationConfiguration.clazz();
        var producer = new ClassHoldBackArtemisInconsistencyRunProducer(LLM, numberOfRuns, numberOfHeldBackClassesPerRun, seed);

        runTeamEvaluation(project, configuration, producer, new ClassArtemisInconsistencyEvaluator(), "_TEAM holdback");
    }

    @DisplayName("Evaluate ArTEMiS Datafile TEAM inconsistency detection")
    @ParameterizedTest(name = "Evaluating ArTEMiS Datafile TEAM for {0}")
    @EnumSource(DatafileArtemisInconsistencyTask.class)
    @Order(5)
    void datafileTeamInconsistencyIT(DatafileArtemisInconsistencyTask project) {
        var configuration = ArtemisInconsistencyEvaluationConfiguration.datafile();
        var producer = new SingleArtemisInconsistencyRunProducer<DatafileArtemisInconsistencyTask>(LLM, configuration);

        runTeamEvaluation(project, configuration, producer, new DatafileArtemisInconsistencyEvaluator(), "_TEAM");
    }

    @DisplayName("Evaluate ArTEMiS Datafile TEAM inconsistency detection using SAD Extensions")
    @ParameterizedTest(name = "Evaluating ArTEMiS Datafile TEAM Extended for {0}")
    @EnumSource(DatafileArtemisInconsistencyTask.class)
    @Order(6)
    void datafileTeamExtendedInconsistencyIT(DatafileArtemisInconsistencyTask project) {
        int numberOfRuns = 5;

        var configuration = ArtemisInconsistencyEvaluationConfiguration.datafile();
        var producer = new DatafileExtendedArtemisInconsistencyRunProducer(LLM, numberOfRuns);

        runTeamEvaluation(project, configuration, producer, new DatafileArtemisInconsistencyEvaluator(), "_TEAM extended");
    }

    private <T extends ArtemisInconsistencyTask> void runMeatEvaluation(T project, ArtemisInconsistencyEvaluationConfiguration configuration,
            SingleArtemisInconsistencyRunProducer<T> producer, ArtemisInconsistencyEvaluator<T> evaluator) {
        logger.info("Start ArTEMiS MEAT evaluation for project {} using {}", project.getEvaluationProject().name(), configuration.name());

        ArdocoResult baseRun = producer.produceBaseRun(project);

        Assertions.assertNotNull(baseRun, "Base run must not be null");

        SingleClassificationResult<String> result = evaluator.evaluateMeat(project, baseRun);

        logExplicitResults(logger, project.getEvaluationProject().name() + " " + configuration.name() + " MEAT", result);
        ArtemisInconsistencyEvaluationWriter.writeMeatResult(project, configuration, result);
    }

    private <T extends ArtemisInconsistencyTask> void runTeamEvaluation(T project, ArtemisInconsistencyEvaluationConfiguration configuration,
            ArtemisInconsistencyRunProducer<T> producer, ArtemisInconsistencyEvaluator<T> evaluator, String logSuffix) {
        logger.info("Start ArTEMiS TEAM evaluation for project {} using {}", project.getEvaluationProject().name(), configuration.name());

        ImmutableMap<ArtemisEvaluationRun, ArdocoResult> runs = producer.produceRuns(project);

        evaluateAndWriteTeamResults(project, configuration, evaluator, runs, logSuffix);
    }

    private <T extends ArtemisInconsistencyTask> void evaluateAndWriteTeamResults(T project, ArtemisInconsistencyEvaluationConfiguration configuration,
            ArtemisInconsistencyEvaluator<T> evaluator, ImmutableMap<ArtemisEvaluationRun, ArdocoResult> runs, String logSuffix) {
        Assertions.assertNotNull(runs, "Runs must not be null");
        Assertions.assertFalse(runs.isEmpty(), "Runs must not be empty");

        var results = Lists.mutable.withAll(evaluator.evaluateTeam(project, runs.toMap()));

        var metrics = ClassificationMetricsCalculator.getInstance();
        if (results.size() == 1) {
            logExtendedResultsWithExpected(logger, project.getEvaluationProject().name() + " " + configuration.name() + logSuffix, results.getFirst(), project
                    .getExpectedResults());
            ArtemisInconsistencyEvaluationWriter.writeTeamResult(project, configuration, results.getFirst(), logSuffix);
        } else {
            var weightedAverageResult = metrics.calculateAverages(results, null)
                    .asList()
                    .stream()
                    .filter(it -> it.getType() == AggregationType.WEIGHTED_AVERAGE)
                    .findFirst()
                    .orElseThrow();

            logResults(logger, project.getEvaluationProject().name() + " " + configuration.name() + logSuffix, weightedAverageResult);
            ArtemisInconsistencyEvaluationWriter.writeTeamResults(project, configuration, results, runs.toMap(), logSuffix);
        }
    }
}
