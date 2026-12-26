/* Licensed under MIT 2022-2026. */
package edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.common.util.CommonUtilities;
import edu.kit.kastel.mcse.ardoco.core.common.util.DataRepositoryHelper;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.AnonymousRunner;
import edu.kit.kastel.mcse.ardoco.core.pipeline.AbstractPipelineStep;
import edu.kit.kastel.mcse.ardoco.id.InconsistencyChecker;
import edu.kit.kastel.mcse.ardoco.id.tests.eval.baseline.InconsistencyBaseline;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.InconsistencyDetectionTask;
import edu.kit.kastel.mcse.ardoco.tlr.connectiongenerator.ConnectionGenerator;
import edu.kit.kastel.mcse.ardoco.tlr.recommendationgenerator.RecommendationGenerator;
import edu.kit.kastel.mcse.ardoco.tlr.text.providers.TextPreprocessingAgent;
import edu.kit.kastel.mcse.ardoco.tlr.textextraction.TextExtraction;

/**
 * Produces the inconsistency detection runs. The first run uses all model elements for the baseline. For each subsequent run a single model element is removed
 * to simulate a Text Entity Absent from Model (TEAM) inconsistency.
 */
public class HoldBackRunResultsProducer {
    protected File inputText;
    protected File inputModel;
    protected ImmutableSortedMap<String, String> additionalConfigs;

    public HoldBackRunResultsProducer() {
    }

    /**
     * Runs ARDoCo or the ARDoCo-backed baseline approach multiple times to produce results. The first run calls ARDoCo normally, in further runs one element is
     * held back each time (so that each element was held back once). This way, we can simulate missing elements.
     *
     * @param goldStandardProject the project that should be run
     * @param useBaselineApproach set to true if the baseline approach should be used instead of ARDoCo
     * @return a map containing the mapping from ModelElement that was held back to the DataStructure that was produced when running ARDoCo without the
     *         ModelElement
     */
    public Map<ArchitectureItem, ArdocoResult> produceHoldBackRunResults(InconsistencyDetectionTask goldStandardProject, boolean useBaselineApproach) {
        Map<ArchitectureItem, ArdocoResult> runs = new LinkedHashMap<>();
        this.initializeInputs(goldStandardProject);

        HoldBackArCoTLModelProvider holdBackArCoTLModelProvider = new HoldBackArCoTLModelProvider(this.inputModel);

        var baseRunData = new ArdocoResult(this.run(goldStandardProject, holdBackArCoTLModelProvider, useBaselineApproach));
        runs.put(null, baseRunData);

        for (int i = 0; i < holdBackArCoTLModelProvider.numberOfActualInstances(); i++) {
            holdBackArCoTLModelProvider.setCurrentHoldBackIndex(i);
            var currentHoldBack = holdBackArCoTLModelProvider.getCurrentHoldBack();
            var currentRunData = this.run(goldStandardProject, holdBackArCoTLModelProvider, useBaselineApproach);
            var result = new ArdocoResult(currentRunData);
            runs.put(currentHoldBack, result);
        }

        return runs;
    }

    /**
     * Runs ARDoCo (or the ARDoCo-backed baseline approach) once with the complete model, i.e., without holding back any model element.
     *
     * @param goldStandardProject the project that should be run
     * @param useBaselineApproach set to true if the baseline approach should be used instead of ARDoCo
     * @return the result of the run with the complete model
     */
    public ArdocoResult produceBaseRunResult(InconsistencyDetectionTask goldStandardProject, boolean useBaselineApproach) {
        this.initializeInputs(goldStandardProject);
        HoldBackArCoTLModelProvider holdBackArCoTLModelProvider = new HoldBackArCoTLModelProvider(this.inputModel);
        return new ArdocoResult(this.run(goldStandardProject, holdBackArCoTLModelProvider, useBaselineApproach));
    }

    private void initializeInputs(InconsistencyDetectionTask goldStandardProject) {
        this.inputModel = goldStandardProject.getArchitectureModelFile(ModelFormat.PCM);
        this.inputText = goldStandardProject.getTextFile();
        this.additionalConfigs = ConfigurationHelper.loadAdditionalConfigs(goldStandardProject.getFilterConfigurationFile());
    }

    /**
     * Runs the part that is specific to each run.
     *
     * @param goldStandardProject            the current project
     * @param holdElementsBackModelConnector the model connector with the held-back model element
     * @param useInconsistencyBaseline       whether the inconsistency baseline is used or ARDoCo's inconsistency checker
     * @return the data repository that is produced
     */
    protected DataRepository run(InconsistencyDetectionTask goldStandardProject, HoldBackArCoTLModelProvider holdElementsBackModelConnector,
            boolean useInconsistencyBaseline) {
        return new AnonymousRunner(goldStandardProject.name()) {
            @Override
            public List<AbstractPipelineStep> initializePipelineSteps(DataRepository dataRepository) {
                var pipelineSteps = new ArrayList<AbstractPipelineStep>();

                var text = CommonUtilities.readInputText(HoldBackRunResultsProducer.this.inputText);
                if (text.isBlank()) {
                    throw new IllegalArgumentException("Cannot deal with empty input text. Maybe there was an error reading the file.");
                }
                DataRepositoryHelper.putInputText(dataRepository, text);
                pipelineSteps.add(TextPreprocessingAgent.get(HoldBackRunResultsProducer.this.additionalConfigs, dataRepository));
                pipelineSteps.add(TextExtraction.get(HoldBackRunResultsProducer.this.additionalConfigs, dataRepository));

                pipelineSteps.add(holdElementsBackModelConnector.get(HoldBackRunResultsProducer.this.additionalConfigs, dataRepository));
                pipelineSteps.add(RecommendationGenerator.get(HoldBackRunResultsProducer.this.additionalConfigs, dataRepository));
                pipelineSteps.add(ConnectionGenerator.get(HoldBackRunResultsProducer.this.additionalConfigs, dataRepository));

                if (useInconsistencyBaseline) {
                    pipelineSteps.add(new InconsistencyBaseline(dataRepository));
                } else {
                    pipelineSteps.add(InconsistencyChecker.get(HoldBackRunResultsProducer.this.additionalConfigs, dataRepository));
                }

                return pipelineSteps;
            }
        }.runWithoutSaving();
    }
}
