/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evaluators;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.MutableMap;
import org.eclipse.collections.api.set.MutableSet;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureComponentModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evalruns.ArtemisEvaluationRun;
import edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper.artemis.evalruns.HeldBackArchitectureItemRun;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.ComponentArtemisInconsistencyTask;
import edu.kit.kastel.mcse.ardoco.id.types.ModelEntityAbsentFromTextInconsistency;
import edu.kit.kastel.mcse.ardoco.metrics.ClassificationMetricsCalculator;
import edu.kit.kastel.mcse.ardoco.metrics.result.SingleClassificationResult;
import edu.kit.kastel.mcse.ardoco.naer.model.NamedEntityType;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.pcm.PcmExtractor;

/**
 * Evaluates ArTEMiS component-based inconsistency detection results.
 */
public class ComponentArtemisInconsistencyEvaluator implements ArtemisInconsistencyEvaluator<ComponentArtemisInconsistencyTask> {
    private static ArchitectureComponentModel createComponentModel(ComponentArtemisInconsistencyTask project) {
        var extractor = new PcmExtractor(project.getArchitectureConfiguration().get().architectureFile().getAbsolutePath(),
                Metamodel.ARCHITECTURE_WITH_COMPONENTS);
        return new ArchitectureComponentModel(extractor.extractModel());
    }

    @Override
    public SingleClassificationResult<String> evaluateMeat(ComponentArtemisInconsistencyTask project, ArdocoResult result) {
        Set<String> expectedUnmentionedModelElements = new LinkedHashSet<>(project.getUnmentionedModelElementIds());
        Set<String> actualUnmentionedModelElements = result.getArtemisInconsistencyState(new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS,
                NamedEntityType.COMPONENT))
                .getInconsistenciesOfType(ModelEntityAbsentFromTextInconsistency.class)
                .stream()
                .map(ModelEntityAbsentFromTextInconsistency::getModelInstanceUid)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        int confusionMatrixSize = result.getSimplePreprocessingData().getText().getLines().size();
        return ClassificationMetricsCalculator.getInstance()
                .calculateMetrics(actualUnmentionedModelElements, expectedUnmentionedModelElements, confusionMatrixSize);
    }

    @Override
    public ImmutableList<SingleClassificationResult<String>> evaluateTeam(ComponentArtemisInconsistencyTask project,
            MutableMap<ArtemisEvaluationRun, ArdocoResult> runs) {
        MutableList<SingleClassificationResult<String>> results = Lists.mutable.empty();

        var goldStandard = project.getGoldstandardForArchitectureModel(createComponentModel(project));

        for (var run : runs.entrySet()) {
            if (!(run.getKey() instanceof HeldBackArchitectureItemRun heldBackRun)) {
                continue;
            }

            ArchitectureItem heldBackElement = heldBackRun.item();
            ArdocoResult result = run.getValue();

            MutableSet<String> expectedSentences = goldStandard.getSentencesWithElement(heldBackElement)
                    .toSet()
                    .stream()
                    .map(s -> s + "," + heldBackElement.getName())
                    .collect(Collectors.toCollection(Sets.mutable::empty));

            var actualSentences = collectDetectedTeamSentencesForHeldBackElement(result, heldBackElement);

            var evaluationResult = ClassificationMetricsCalculator.getInstance()
                    .calculateMetrics(actualSentences, expectedSentences, result.getSimplePreprocessingData().getText().getLines().size());

            results.add(evaluationResult);
        }

        return results.toImmutable();
    }

    /**
     * Evaluates TEAM detection on a run in which no model element was held back. Since the model is complete, no TEAM inconsistencies are expected, i.e., the
     * gold standard is empty and every detected sentence (sentences with unlinked named entities) counts as a false positive.
     *
     * @param project the project
     * @param result  the result of the run without holdback
     * @return the classification result against an empty gold standard
     */
    public SingleClassificationResult<String> evaluateTeamWithoutHoldback(ComponentArtemisInconsistencyTask project, ArdocoResult result) {
        Set<String> expectedSentences = Set.of();
        Set<String> actualSentences = collectDetectedTeamSentences(result);

        return ClassificationMetricsCalculator.getInstance()
                .calculateMetrics(actualSentences, expectedSentences, result.getSimplePreprocessingData().getText().getLines().size());
    }

    private Set<String> collectDetectedTeamSentences(ArdocoResult result) {
        var artemisConnectionState = result.getArtemisConnectionState(new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS, NamedEntityType.COMPONENT));

        return artemisConnectionState.getUnlinkedNamedEntities()
                .stream()
                .map(NamedArchitectureEntity::getOccurrences)
                .flatMap(java.util.Collection::stream)
                .map(occ -> occ.getSentenceNumber() + "")
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> collectDetectedTeamSentencesForHeldBackElement(ArdocoResult result, ArchitectureItem heldBackElement) {
        var artemisConnectionState = result.getArtemisConnectionState(new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS, NamedEntityType.COMPONENT));

        Set<String> sentencesMentioningHeldBackElement = artemisConnectionState.getTraceLinks()
                .stream()
                .filter(traceLink -> traceLink.getSecondEndpoint().getId().equals(heldBackElement.getId()))
                .map(tl -> tl.getFirstEndpoint().getSentenceNumber() + "," + tl.getSecondEndpoint().getName())
                .collect(Collectors.toSet());

        Set<String> unlinkedEntitySentences = artemisConnectionState.getUnlinkedNamedEntities()
                .stream()
                .map(NamedArchitectureEntity::getOccurrences)
                .flatMap(java.util.Collection::stream)
                .map(occ -> occ.getSentenceNumber() + "," + occ.getName())
                .collect(Collectors.toSet());

        Set<String> detectedSentences = new LinkedHashSet<>();
        detectedSentences.addAll(sentencesMentioningHeldBackElement);
        detectedSentences.addAll(unlinkedEntitySentences);

        return detectedSentences;
    }
}
