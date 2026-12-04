/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.id.tests.integration.inconsistencyhelper;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.store.embedding.CosineSimilarity;
import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.tests.eval.EvaluationHelper;
import edu.kit.kastel.mcse.ardoco.id.execution.runner.ArchitecturalStylePatternInconsistencyDetection;
import edu.kit.kastel.mcse.ardoco.id.states.ArchitecturalStylePatternInconsistency;
import edu.kit.kastel.mcse.ardoco.id.states.ArchitecturalStylePatternInconsistencyState;
import edu.kit.kastel.mcse.ardoco.id.states.ArchitecturalStylePatternInconsistencyStateImpl;
import edu.kit.kastel.mcse.ardoco.id.tests.tasks.ArchitecturalStylePatternInconsistencyDetectionTask;
import edu.kit.kastel.mcse.ardoco.metrics.ClassificationMetricsCalculator;
import edu.kit.kastel.mcse.ardoco.metrics.result.SingleClassificationResult;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.CodeConfiguration;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;

public class ArchitecturalStylePatternInconsistencyDetectionEvaluation {

    private static final Logger logger = LoggerFactory.getLogger(ArchitecturalStylePatternInconsistencyDetectionEvaluation.class);
    private static final String EMBEDDING_MODEL_NAME = "text-embedding-3-large";
    private static final double EMBEDDING_SIMILARITY_THRESHOLD = 0.4;
    // currently, we use these as normalizations for results for our evaluation. In the future we should implement a better generalizable way of dealing with the problem of correct findings that are not recognized as such.
    private static final Map<String, String> KNOWN_ABBREVIATIONS = Map.ofEntries(Map.entry("rest", "representational state transfer"), Map.entry("restful",
            "representational state transfer"), Map.entry("dto", "data transfer object"), Map.entry("dtos", "data transfer object"), Map.entry("dao",
                    "data access object"), Map.entry("mvc", "model view controller"), Map.entry("model-view-controller", "model view controller"), Map.entry(
                            "mvvm", "model view viewmodel"), Map.entry("model-view-viewmodel", "model view viewmodel"), Map.entry("mvp",
                                    "model view presenter"), Map.entry("model-view-presenter", "model view presenter"), Map.entry("soa",
                                            "service oriented architecture"), Map.entry("service-oriented architecture", "service oriented architecture"), Map
                                                    .entry("eda", "event driven architecture"), Map.entry("event-driven architecture",
                                                            "event driven architecture"), Map.entry("cqrs", "command query responsibility segregation"), Map
                                                                    .entry("di", "dependency injection"), Map.entry("ioc", "inversion of control"), Map.entry(
                                                                            "orm", "object relational mapping"), Map.entry("object-relational mapping",
                                                                                    "object relational mapping"), Map.entry("data transfer objects",
                                                                                            "data transfer object"), Map.entry(
                                                                                                    "model view controller architecture",
                                                                                                    "model view controller"), Map.entry(
                                                                                                            "object relational mapper",
                                                                                                            "object relational mapping"), Map.entry(
                                                                                                                    "facade class", "facade"), Map.entry(
                                                                                                                            "lazy load", "lazy loading"), Map
                                                                                                                                    .entry("dirty flags",
                                                                                                                                            "dirty flag"), Map
                                                                                                                                                    .entry("dirty flag pattern",
                                                                                                                                                            "dirty flag"),
            Map.entry("restful architecture", "rest"), Map.entry("representational state transfer", "rest"), Map.entry("microkernel architectural style",
                    "microkernel"), Map.entry("microkernel architecture", "microkernel"), Map.entry("hexagonal architecture", "hexagonal"), Map.entry(
                            "event driven architecture", "event driven"), Map.entry("event driven architectural style", "event driven"), Map.entry("rest ful",
                                    "rest"), Map.entry("lazily loaded", "lazy loading"), Map.entry("pageobjects", "page object"), Map.entry("page objects",
                                            "page object"), Map.entry("hexagonal architecture style", "hexagonal"), Map.entry("pipes and filters",
                                                    "pipe and filter"), Map.entry("the pipeline", "pipeline"), Map.entry("transactional outbox", "outbox"));
    private static final Set<String> ACRONYM_FILLER_WORDS = Set.of("of", "and", "the", "for", "to", "in", "on");
    private final Map<String, Embedding> embeddingCache = new LinkedHashMap<>();
    private EmbeddingModel embeddingModel;

    private final ArchitecturalStylePatternInconsistencyDetectionTask task;
    private final LargeLanguageModel llmForNer;
    private final LargeLanguageModel validationAgentLlm;

    public ArchitecturalStylePatternInconsistencyDetectionEvaluation(ArchitecturalStylePatternInconsistencyDetectionTask task, LargeLanguageModel llmForNer,
            LargeLanguageModel validationAgentLlm) {
        this.task = task;
        this.llmForNer = llmForNer;
        this.validationAgentLlm = validationAgentLlm;
    }

    public SingleClassificationResult<String> runInconsistencyDetectionEvaluation(CodeConfiguration.CodeConfigurationType configurationType) {
        ArdocoResult result = runArdoco(configurationType);
        return evaluateInconsistencyDetection(result);
    }

    public ImmutableList<SingleClassificationResult<String>> runInconsistencyDetectionExtendedEvaluation(
            CodeConfiguration.CodeConfigurationType configurationType) {
        MutableList<SingleClassificationResult<String>> results = Lists.mutable.empty();

        for (int runIndex = 0; runIndex < 5; runIndex++) {
            ArdocoResult result = runExtendedArdoco(configurationType, runIndex);
            var evaluationResult = evaluateExtendedInconsistencyDetection(result, runIndex);
            results.add(evaluationResult);
        }

        return results.toImmutable();
    }

    public SingleClassificationResult<String> runNerEvaluation() {
        ArdocoResult result = runArdoco();
        return evaluateNer(result);
    }

    public ArdocoResult runArdoco(CodeConfiguration.CodeConfigurationType configurationType) {
        String projectName = task.getEvaluationProject().name();
        File documentationFile = task.getTextFile();

        CodeConfiguration codeConfiguration = switch (configurationType) {
            case DIRECTORY -> new CodeConfiguration(task.getCodeDirectory(), CodeConfiguration.CodeConfigurationType.DIRECTORY);
            case ACM_FILE -> new CodeConfiguration(task.getEvaluationProject().getCodeModelFromResources(), CodeConfiguration.CodeConfigurationType.ACM_FILE);
            default -> throw new IllegalArgumentException("Unknown configuration type");
        };

        var runner = new ArchitecturalStylePatternInconsistencyDetection(projectName);
        runner.setUp(documentationFile, codeConfiguration, SortedMaps.immutable.empty(), llmForNer, validationAgentLlm);

        return new ArdocoResult(Objects.requireNonNull(runner.runWithoutSaving()));
    }

    private ArdocoResult runExtendedArdoco(CodeConfiguration.CodeConfigurationType configurationType, int runIndex) {
        String projectName = task.getEvaluationProject().name();
        File documentationFile = EvaluationHelper.loadFileFromResources("/architectural-style-pattern-text-extensions/" + projectName.toLowerCase(
                Locale.ROOT) + "/extension-" + runIndex + ".txt");

        CodeConfiguration codeConfiguration = switch (configurationType) {
            case DIRECTORY -> new CodeConfiguration(task.getCodeDirectory(), CodeConfiguration.CodeConfigurationType.DIRECTORY);
            case ACM_FILE -> new CodeConfiguration(task.getEvaluationProject().getCodeModelFromResources(), CodeConfiguration.CodeConfigurationType.ACM_FILE);
            default -> throw new IllegalArgumentException("Unknown configuration type");
        };

        var runner = new ArchitecturalStylePatternInconsistencyDetection(projectName);
        runner.setUp(documentationFile, codeConfiguration, SortedMaps.immutable.empty(), llmForNer, validationAgentLlm);

        return new ArdocoResult(Objects.requireNonNull(runner.runWithoutSaving()));
    }

    public ArdocoResult runArdoco() {
        return runArdoco(CodeConfiguration.CodeConfigurationType.ACM_FILE);
    }

    private SingleClassificationResult<String> evaluateInconsistencyDetection(ArdocoResult result) {
        Set<String> expected = getExpectedInvalidOccurrences();
        Set<String> actual = getActualInvalidOccurrences(result);

        return ClassificationMetricsCalculator.getInstance().calculateMetrics(actual, expected, null); // confusionMatrixSum=sentences x architecturalStylePatterns x 2 (not calculatable because #patterns is not fixed)
    }

    private SingleClassificationResult<String> evaluateExtendedInconsistencyDetection(ArdocoResult result, int runIndex) {
        Set<String> expected = getExpectedInvalidOccurrences();
        expected.addAll(getExpectedExtendedInvalidOccurrences(runIndex));
        Set<String> actual = getActualInvalidOccurrencesExtended(result, runIndex);

        return ClassificationMetricsCalculator.getInstance().calculateMetrics(actual, expected, null); // confusionMatrixSum=sentences x architecturalStylePatterns x 2 (not calculatable because #patterns is not fixed)
    }

    private Set<String> getExpectedInvalidOccurrences() {
        return task.getGoldStandardEntries()
                .stream()
                .filter(entry -> !entry.valid())
                .map(entry -> entry.line() + "," + simpleNormalize(entry.architecturalStylePattern()) + ",false")
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> getExpectedExtendedInvalidOccurrences(int runIndex) {
        File file = EvaluationHelper.loadFileFromResources("/architectural-style-pattern-text-extensions/" + task.getEvaluationProject()
                .name()
                .toLowerCase(Locale.ROOT) + "/goldstandard-extension-" + runIndex + ".csv");

        List<String> goldLines;
        try {
            goldLines = Files.readAllLines(file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        goldLines.removeFirst();
        goldLines.removeIf(String::isBlank);

        return goldLines.stream().map(line -> {
            String[] parts = line.split(",");
            if (parts.length < 3) {
                throw new IllegalArgumentException("Invalid architectural style/pattern extension gold standard line: " + line);
            }

            int sentenceNumber = Integer.parseInt(parts[0].trim());
            String architecturalStylePattern = simpleNormalize(parts[1].trim());
            boolean valid = Boolean.parseBoolean(parts[2].trim());
            if (valid) {
                return null;
            }

            return sentenceNumber + "," + architecturalStylePattern + "," + valid;
        }).filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> getActualInvalidOccurrences(ArdocoResult result) {
        ArchitecturalStylePatternInconsistencyState state = getArchitecturalStylePatternInconsistencyState(result);
        List<String> goldStandardNames = getGoldStandardNerNames();

        Set<String> actual = new LinkedHashSet<>();

        actual.addAll(state.getInconsistencies()
                .stream()
                .map(ArchitecturalStylePatternInconsistency::statement)
                .map(statement -> statement.sentenceNumber() + "," + matchGoldStandardName(statement.getArchitecturalStylePatternDisplayName(),
                        goldStandardNames) + ",false")
                .toList());

        return actual;
    }

    private Set<String> getActualInvalidOccurrencesExtended(ArdocoResult result, Integer runIndex) {
        ArchitecturalStylePatternInconsistencyState state = getArchitecturalStylePatternInconsistencyState(result);
        List<String> goldStandardNames = getGoldStandardNamesExtended(runIndex);

        Set<String> actual = new LinkedHashSet<>();

        actual.addAll(state.getInconsistencies()
                .stream()
                .map(ArchitecturalStylePatternInconsistency::statement)
                .map(statement -> statement.sentenceNumber() + "," + matchGoldStandardName(statement.getArchitecturalStylePatternDisplayName(),
                        goldStandardNames) + ",false")
                .toList());

        return actual;
    }

    private SingleClassificationResult<String> evaluateNer(ArdocoResult result) {
        Set<String> expectedOccurrences = task.getExpectedOccurrences()
                .stream()
                .map(pair -> pair.first() + "," + simpleNormalize(pair.second()))
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Set<String> actualOccurrences = getActualNerOccurrences(result);

        return ClassificationMetricsCalculator.getInstance().calculateMetrics(actualOccurrences, expectedOccurrences, null); // confusionMatrixSum=sentences x architecturalStylePatterns (not calculatable because #patterns is not fixed)
    }

    private Set<String> getActualNerOccurrences(ArdocoResult result) {
        ArchitecturalStylePatternInconsistencyState state = getArchitecturalStylePatternInconsistencyState(result);
        List<String> goldStandardNames = getGoldStandardNerNames();

        Set<String> actual = new LinkedHashSet<>();

        actual.addAll(state.getValidatedStatements()
                .stream()
                .map(statement -> statement.sentenceNumber() + "," + matchGoldStandardName(statement.getArchitecturalStylePatternDisplayName(),
                        goldStandardNames))
                .toList());

        actual.addAll(state.getInconsistencies()
                .stream()
                .map(ArchitecturalStylePatternInconsistency::statement)
                .map(statement -> statement.sentenceNumber() + "," + matchGoldStandardName(statement.getArchitecturalStylePatternDisplayName(),
                        goldStandardNames))
                .toList());

        return actual;
    }

    private List<String> getGoldStandardNerNames() {
        return task.getExpectedOccurrences().stream().map(pair -> simpleNormalize(pair.second())).distinct().toList();
    }

    private List<String> getGoldStandardNamesExtended(int runIndex) {
        Set<String> names = new LinkedHashSet<>(getGoldStandardNerNames());

        File file = EvaluationHelper.loadFileFromResources("/architectural-style-pattern-text-extensions/" + task.getEvaluationProject()
                .name()
                .toLowerCase(Locale.ROOT) + "/goldstandard-extension-" + runIndex + ".csv");

        List<String> goldLines;
        try {
            goldLines = Files.readAllLines(file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        goldLines.removeFirst();
        goldLines.removeIf(String::isBlank);

        for (String line : goldLines) {
            String[] parts = line.split(",");
            if (parts.length < 3) {
                throw new IllegalArgumentException("Invalid extension gold standard line: " + line);
            }

            names.add(simpleNormalize(parts[1].trim()));
        }

        return List.copyOf(names);
    }

    /**
     * Maps a detected style/pattern name to the matching gold standard name. First tries simple matching (see {@link #simpleNormalize(String)}); if that fails,
     * uses embedding similarity (same model and threshold as the Artemis connection generation) and picks the most similar gold standard name above the
     * threshold. If nothing matches, the simply normalized detected name is returned.
     */
    private String matchGoldStandardName(String detectedName, List<String> goldStandardNames) {
        String normalizedDetectedName = simpleNormalize(detectedName);
        if (goldStandardNames.contains(normalizedDetectedName)) {
            return normalizedDetectedName;
        }

        for (String goldStandardName : goldStandardNames) {
            if (areAbbreviationEquivalent(normalizedDetectedName, goldStandardName)) {
                logger.info("Abbreviation match: '{}' -> '{}'", detectedName, goldStandardName);
                return goldStandardName;
            }
        }

        Embedding detectedEmbedding = getEmbedding(normalizedDetectedName);
        String bestMatch = null;
        double bestSimilarity = EMBEDDING_SIMILARITY_THRESHOLD;
        for (String goldStandardName : goldStandardNames) {
            double similarity = CosineSimilarity.between(detectedEmbedding, getEmbedding(goldStandardName));
            System.out.println("similarity: " + similarity + "for " + goldStandardName + "and " + normalizedDetectedName);
            if (similarity >= bestSimilarity) {
                bestSimilarity = similarity;
                bestMatch = goldStandardName;
            }
        }

        if (bestMatch != null) {
            logger.info("Embedding match: '{}' -> '{}' (similarity {})", detectedName, bestMatch, bestSimilarity);
            return bestMatch;
        }
        return normalizedDetectedName;
    }

    private Embedding getEmbedding(String text) {
        return embeddingCache.computeIfAbsent(text, key -> getEmbeddingModel().embed(TextSegment.from(key)).content());
    }

    private EmbeddingModel getEmbeddingModel() {
        if (embeddingModel == null) {
            String openaiApiKey = Environment.getEnv("OPENAI_API_KEY");
            if (openaiApiKey == null) {
                throw new IllegalStateException("OPENAI_API_KEY environment variable is not set. Please set it to use the OpenAI embedding model.");
            }
            embeddingModel = new OpenAiEmbeddingModel.OpenAiEmbeddingModelBuilder().modelName(EMBEDDING_MODEL_NAME).apiKey(openaiApiKey).build();
        }
        return embeddingModel;
    }

    private ArchitecturalStylePatternInconsistencyState getArchitecturalStylePatternInconsistencyState(ArdocoResult result) {
        return result.dataRepository()
                .getData(ArchitecturalStylePatternInconsistencyState.ID, ArchitecturalStylePatternInconsistencyStateImpl.class)
                .orElseThrow(() -> new IllegalStateException("No ArchitecturalStylePatternInconsistencyState found."));
    }

    /**
     * Normalizes a style/pattern name for simple matching: lower case, trimmed, the word "pattern" removed, and whitespace collapsed.
     */
    private static String simpleNormalize(String name) {
        Objects.requireNonNull(name, "name must not be null");
        return name.toLowerCase(Locale.ROOT).replaceAll("\\bpatterns?\\b", " ").replaceAll("\\s+", " ").trim();
    }

    /**
     * Checks whether two (simply normalized) names denote the same thing because one is an abbreviation of the other, e.g. "dto" and "data transfer object" or
     * "rest" and "representational state transfer". Uses {@link #KNOWN_ABBREVIATIONS} for irregular cases and {@link #isAcronymOf(String, String)} for unseen
     * ones.
     */
    private static boolean areAbbreviationEquivalent(String first, String second) {
        String expandedFirst = KNOWN_ABBREVIATIONS.getOrDefault(first, first);
        String expandedSecond = KNOWN_ABBREVIATIONS.getOrDefault(second, second);
        if (expandedFirst.equals(expandedSecond)) {
            return true;
        }
        return isAcronymOf(first, expandedSecond) || isAcronymOf(second, expandedFirst);
    }

    /**
     * Checks whether {@code acronym} (a single word, e.g. "rest" or "dtos") can be built from the words of {@code phrase} by taking a non-empty prefix of each
     * word in order (e.g. "re" + "s" + "t" for "representational state transfer"). Hyphens separate words, filler words such as "of" or "and" may be skipped,
     * and a trailing plural "s" of the acronym is tolerated.
     */
    private static boolean isAcronymOf(String acronym, String phrase) {
        if (acronym.length() < 2 || !acronym.matches("[a-z0-9]+")) {
            return false;
        }
        List<String> words = List.of(phrase.split("[\\s\\-_/]+"));
        if (words.size() < 2) {
            return false;
        }
        return matchesAcronym(acronym, 0, words, 0) || (acronym.endsWith("s") && acronym.length() > 2 && matchesAcronym(acronym.substring(0, acronym
                .length() - 1), 0, words, 0));
    }

    private static boolean matchesAcronym(String acronym, int acronymIndex, List<String> words, int wordIndex) {
        if (wordIndex == words.size()) {
            return acronymIndex == acronym.length();
        }
        String word = words.get(wordIndex);
        if (ACRONYM_FILLER_WORDS.contains(word) && matchesAcronym(acronym, acronymIndex, words, wordIndex + 1)) {
            return true;
        }
        int maxPrefixLength = Math.min(word.length(), acronym.length() - acronymIndex);
        for (int prefixLength = 1; prefixLength <= maxPrefixLength; prefixLength++) {
            if (acronym.regionMatches(acronymIndex, word, 0, prefixLength) && matchesAcronym(acronym, acronymIndex + prefixLength, words, wordIndex + 1)) {
                return true;
            }
        }
        return false;
    }
}
