/* Licensed under MIT 2024-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.informants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import edu.kit.kastel.mcse.ardoco.core.api.entity.Entity;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureComponentModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModelWithComponentsAndInterfaces;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Model;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelStates;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodePackage;
import edu.kit.kastel.mcse.ardoco.core.common.similarity.wordsim.WordSimUtils;
import edu.kit.kastel.mcse.ardoco.core.common.similarity.wordsim.measures.levenshtein.LevenshteinMeasure;
import edu.kit.kastel.mcse.ardoco.core.common.util.CommonTextToolsConfig;
import edu.kit.kastel.mcse.ardoco.core.common.util.DataRepositoryHelper;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Informant;

public class LlmArchitectureProviderInformant extends Informant {
    private static final String MODEL_STATES_DATA = "ModelStatesData";

    private static final Logger logger = LoggerFactory.getLogger(LlmArchitectureProviderInformant.class);

    private final ChatModel chatLanguageModel;
    // A null prompt means that the corresponding step is not used.
    private final @Nullable LlmArchitecturePrompt documentationPrompt;
    private final @Nullable LlmArchitecturePrompt codePrompt;
    private final @Nullable LlmArchitecturePrompt aggregationPrompt;
    private final LlmArchitecturePrompt.@Nullable Features codeFeature;

    public LlmArchitectureProviderInformant(DataRepository dataRepository, LargeLanguageModel largeLanguageModel, @Nullable LlmArchitecturePrompt documentation,
            @Nullable LlmArchitecturePrompt code, LlmArchitecturePrompt.@Nullable Features codeFeature, @Nullable LlmArchitecturePrompt aggregation) {
        this(dataRepository, largeLanguageModel.create(), documentation, code, codeFeature, aggregation);
    }

    LlmArchitectureProviderInformant(DataRepository dataRepository, ChatModel chatLanguageModel, @Nullable LlmArchitecturePrompt documentation,
            @Nullable LlmArchitecturePrompt code, LlmArchitecturePrompt.@Nullable Features codeFeature, @Nullable LlmArchitecturePrompt aggregation) {
        super(LlmArchitectureProviderInformant.class.getSimpleName(), dataRepository);
        this.chatLanguageModel = chatLanguageModel;
        this.documentationPrompt = documentation;
        this.codePrompt = code;
        this.codeFeature = codeFeature;
        this.aggregationPrompt = aggregation;
        if (documentationPrompt == null && codePrompt == null) {
            throw new IllegalArgumentException("At least one prompt must be provided");
        }
        if (documentationPrompt != null && codePrompt != null && aggregationPrompt == null) {
            logger.info("Using Similarity Metrics to aggregate the component names");
        }
        if (codePrompt != null && codeFeature == null) {
            throw new IllegalArgumentException("Code prompt requires a code feature");
        }
    }

    @Override
    protected void process() {
        List<String> componentNamesDocumentation = new ArrayList<>();
        List<String> componentNamesCode = new ArrayList<>();
        if (documentationPrompt != null)
            documentationToArchitecture(documentationPrompt, componentNamesDocumentation);
        if (codePrompt != null)
            codeToArchitecture(codePrompt, Objects.requireNonNull(codeFeature, "checked in the constructor"), componentNamesCode);

        List<String> componentNames = new ArrayList<>();

        if (aggregationPrompt != null) {
            var allComponentNames = Stream.concat(componentNamesDocumentation.stream(), componentNamesCode.stream()).toList();
            var aggregation = chatLanguageModel.chat(aggregationPrompt.getTemplates().getFirst().formatted(String.join("\n", allComponentNames)));
            logger.info("Response (Aggregation): {}", aggregation);
            parseComponentNames(aggregation, componentNames);
        } else if (documentationPrompt != null && codePrompt != null) {
            componentNames = mergeViaSimilarity(componentNamesDocumentation, componentNamesCode);
        } else {
            // If only one prompt is provided, use the component names from that prompt
            componentNames = Stream.concat(componentNamesDocumentation.stream(), componentNamesCode.stream()).toList();
        }

        componentNames = componentNames.stream()
                .map(it -> it.replace("Components", "").replace("Component", "").trim())
                .map(this::toCamelCase)
                .filter(it -> !it.isBlank())
                .distinct()
                .sorted()
                .toList();

        if (logger.isInfoEnabled()) {
            logger.info("Component names:\n{}", String.join("\n", componentNames));
        }
        buildModel(componentNames);
    }

    private String toCamelCase(String name) {
        if (!name.contains(" ")) {
            return name;
        }
        String[] parts = name.split(" ");
        StringBuilder camelCaseName = new StringBuilder();
        for (String part : parts) {
            if (!part.isBlank()) {
                camelCaseName.append(part.substring(0, 1).toUpperCase());
                if (part.length() > 1) {
                    camelCaseName.append(part.substring(1).toLowerCase());
                }
            }
        }
        return camelCaseName.toString();
    }

    private List<String> mergeViaSimilarity(List<String> componentNamesDocumentation, List<String> componentNamesCode) {
        WordSimUtils simUtils = new WordSimUtils();
        simUtils.setMeasures(Collections.singletonList(new LevenshteinMeasure(CommonTextToolsConfig.LEVENSHTEIN_MIN_LENGTH,
                CommonTextToolsConfig.LEVENSHTEIN_MAX_DISTANCE, 0.5)));
        List<String> componentNames = new ArrayList<>();
        for (String componentName : Stream.concat(componentNamesDocumentation.stream(), componentNamesCode.stream()).toList()) {
            if (componentNames.stream().noneMatch(it -> simUtils.areWordsSimilar(it, componentName))) {
                componentNames.add(componentName);
            } else {
                logger.info("Similar component name found (skipping): {}", componentName);
            }
        }
        return componentNames;
    }

    private void documentationToArchitecture(LlmArchitecturePrompt prompt, List<String> componentNames) {
        var inputText = DataRepositoryHelper.getInputText(dataRepository);
        parseComponentsFromAiRequests(componentNames, prompt.getTemplates(), inputText);
    }

    private void codeToArchitecture(LlmArchitecturePrompt prompt, LlmArchitecturePrompt.Features feature, List<String> componentNames) {
        var models = DataRepositoryHelper.getModelStatesData(dataRepository);
        // The ExArch runners provide CODE_WITH_COMPILATION_UNITS. Its package order matches the original (ICSA'25) code model, so prefer it.
        Model model = models.getModel(Metamodel.CODE_WITH_COMPILATION_UNITS);
        if (model == null) {
            model = models.getModel(Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES);
        }
        if (!(model instanceof CodeModel codeModel)) {
            throw new IllegalStateException(
                    "The code prompt needs a code model, but the model states contain none of " + Metamodel.CODE_WITH_COMPILATION_UNITS + ", " + Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES);
        }

        parseComponentsFromAiRequests(componentNames, prompt.getTemplates(feature), createCodePromptInput(codeModel, feature));
    }

    static String createCodePromptInput(CodeModel codeModel, LlmArchitecturePrompt.Features feature) {
        var packages = codeModel.getAllPackages().stream().filter(it -> !it.getContent().isEmpty()).toList();
        return switch (feature) {
            case PACKAGES -> String.join("\n", packages.stream().map(LlmArchitectureProviderInformant::getPackageName).toList());
            case PACKAGES_AND_THEIR_CLASSES -> {
                var packagesWithClasses = packages.stream().map(p -> {
                    var packageName = getPackageName(p);
                    var classes = p.getContent().stream().flatMap(it -> it.getAllCompilationUnits().stream()).map(Entity::getName).distinct().sorted().toList();
                    return packageName + " (" + String.join(", ", classes) + ")";
                }).toList();
                yield String.join("\n", packagesWithClasses);
            }
        };
    }

    private void parseComponentsFromAiRequests(List<String> componentNames, List<String> templates, String dataForFirstPrompt) {
        String startMessage = templates.getFirst().formatted(dataForFirstPrompt);
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(UserMessage.from(startMessage));

        var initialResponse = chatLanguageModel.chat(messages).aiMessage();
        messages.add(initialResponse);
        logger.info("Initial Response: {}", initialResponse.text());

        for (String nextMessage : templates.stream().skip(1).toList()) {
            messages.add(UserMessage.from(nextMessage));
            var response = chatLanguageModel.chat(messages).aiMessage();
            logger.info("Response: {}", response.text());
            messages.add(response);
        }

        parseComponentNames(((AiMessage) messages.getLast()).text(), componentNames);
    }

    private static String getPackageName(CodePackage codePackage) {
        List<String> packageName = new ArrayList<>();
        packageName.add(codePackage.getName());
        var parent = codePackage.getParent();
        while (parent != null) {
            packageName.add(parent.getName());
            parent = parent.getParent();
        }
        packageName = packageName.reversed();
        return String.join(".", packageName);
    }

    private void parseComponentNames(String response, List<String> componentNames) {
        for (String line : response.split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            line = line.trim();

            if (line.startsWith("-")) {
                // Defined Format "- Name1"
                var name = line.substring(1).trim();
                componentNames.add(name);
            } else {
                logger.warn("Could not parse component name: {}", line);
            }
        }
    }

    private void buildModel(List<String> componentNames) {
        List<ArchitectureItem> componentList = componentNames.stream()
                .map(it -> new ArchitectureComponent(it, it, new TreeSet<>(), new TreeSet<>(), new TreeSet<>(), "Component"))
                .collect(Collectors.toList());
        ArchitectureModel am = new ArchitectureComponentModel(new ArchitectureModelWithComponentsAndInterfaces(componentList));
        Optional<ModelStates> modelStatesOptional = dataRepository.getData(MODEL_STATES_DATA, ModelStates.class);
        var modelStates = modelStatesOptional.orElseGet(ModelStates::new);

        modelStates.addModel(am.getMetamodel(), am);

        if (modelStatesOptional.isEmpty()) {
            dataRepository.addData(MODEL_STATES_DATA, modelStates);
        }
    }
}
