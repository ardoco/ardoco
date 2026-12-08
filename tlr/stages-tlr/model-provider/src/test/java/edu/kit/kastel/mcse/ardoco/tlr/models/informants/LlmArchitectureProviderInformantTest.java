/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.informants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import edu.kit.kastel.mcse.ardoco.core.api.entity.Entity;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureComponentModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelStates;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.java.JavaExtractor;

/**
 * Checks that the code prompt of ExArch reaches the code model the ExArch runners provide ({@link Metamodel#CODE_WITH_COMPILATION_UNITS}) and feeds the LLM
 * the expected package list. No real LLM is called.
 */
class LlmArchitectureProviderInformantTest {

    private static final String TEASTORE_CODE = "src/test/resources/teastore/code";

    private static final String TEASTORE_PACKAGES = String.join("\n", //
            "tools.descartes.teastore.recommender.algorithm", //
            "tools.descartes.teastore.auth", //
            "tools.descartes.teastore.recommender.algorithm.impl.cf", //
            "tools.descartes", //
            "tools.descartes.teastore.recommender.algorithm.impl", //
            "tools.descartes.teastore.recommender.algorithm.impl.orderbased", //
            "tools.descartes.teastore.recommender.algorithm.impl.pop", //
            "tools.descartes.teastore.recommender", //
            "tools.descartes.teastore.auth.rest", //
            "tools.descartes.teastore.recommender.rest", //
            "tools.descartes.teastore.auth.security", //
            "tools.descartes.teastore.recommender.servlet", //
            "tools.descartes.teastore.auth.startup", //
            "tools.descartes.teastore", //
            "tools");

    private static final String LLM_ANSWER = "- Auth Component\n- Recommender";

    @Test
    void codePromptUsesCodeModelOfExArchRunners() {
        var chatModel = new RecordingChatModel();
        var dataRepository = dataRepositoryWith(extractTeaStore(Metamodel.CODE_WITH_COMPILATION_UNITS));

        new LlmArchitectureProviderInformant(dataRepository, chatModel, null, LlmArchitecturePrompt.EXTRACT_FROM_CODE, LlmArchitecturePrompt.Features.PACKAGES,
                null).run();

        var templates = LlmArchitecturePrompt.EXTRACT_FROM_CODE.getTemplates(LlmArchitecturePrompt.Features.PACKAGES);
        assertEquals(templates.size(), chatModel.requests.size());
        var firstMessage = assertInstanceOf(UserMessage.class, chatModel.requests.getFirst().messages().getFirst());
        assertEquals(templates.getFirst().formatted(TEASTORE_PACKAGES), firstMessage.singleText());

        var models = dataRepository.getData(ModelStates.ID, ModelStates.class).orElseThrow();
        var architecture = assertInstanceOf(ArchitectureComponentModel.class, models.getModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS));
        assertEquals(List.of("Auth", "Recommender"), architecture.getContent().stream().map(Entity::getName).toList());
    }

    @Test
    void codePromptFallsBackToCodeModelWithPackages() {
        var chatModel = new RecordingChatModel();
        var dataRepository = dataRepositoryWith(extractTeaStore(Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES));

        new LlmArchitectureProviderInformant(dataRepository, chatModel, null, LlmArchitecturePrompt.EXTRACT_FROM_CODE, LlmArchitecturePrompt.Features.PACKAGES,
                null).run();

        assertEquals(LlmArchitecturePrompt.EXTRACT_FROM_CODE.getTemplates(LlmArchitecturePrompt.Features.PACKAGES).size(), chatModel.requests.size());
    }

    @Test
    void codePromptWithoutCodeModelFails() {
        var chatModel = new RecordingChatModel();
        var modelStates = new ModelStates();
        var dataRepository = new DataRepository();
        dataRepository.addData(ModelStates.ID, modelStates);
        var informant = new LlmArchitectureProviderInformant(dataRepository, chatModel, null, LlmArchitecturePrompt.EXTRACT_FROM_CODE,
                LlmArchitecturePrompt.Features.PACKAGES, null);

        var exception = assertThrows(IllegalStateException.class, informant::run);

        assertTrue(exception.getMessage().contains(Metamodel.CODE_WITH_COMPILATION_UNITS.toString()));
        assertTrue(exception.getMessage().contains(Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES.toString()));
        assertTrue(chatModel.requests.isEmpty());
    }

    @Test
    void packagesAndTheirClassesInput() {
        var input = LlmArchitectureProviderInformant.createCodePromptInput(extractTeaStore(Metamodel.CODE_WITH_COMPILATION_UNITS),
                LlmArchitecturePrompt.Features.PACKAGES_AND_THEIR_CLASSES);
        var lines = input.lines().toList();

        assertEquals(TEASTORE_PACKAGES.lines().count(), lines.size());
        assertEquals("tools.descartes.teastore.auth.rest (AuthCartRest, AuthUserActionsRest, ReadyRest)", lines.get(8));
        assertEquals("tools.descartes.teastore.recommender.algorithm.impl.cf (PreprocessedSlopeOneRecommender, SlopeOneRecommender)", lines.get(2));
    }

    private CodeModel extractTeaStore(Metamodel metamodel) {
        var codeModel = new JavaExtractor(new CodeItemRepository(), TEASTORE_CODE, metamodel).extractModel();
        assertNotNull(codeModel);
        assertEquals(metamodel, codeModel.getMetamodel());
        return codeModel;
    }

    private DataRepository dataRepositoryWith(CodeModel codeModel) {
        var modelStates = new ModelStates();
        modelStates.addModel(codeModel.getMetamodel(), codeModel);
        var dataRepository = new DataRepository();
        dataRepository.addData(ModelStates.ID, modelStates);
        return dataRepository;
    }

    private final class RecordingChatModel implements ChatModel {
        private final List<ChatRequest> requests = new ArrayList<>();

        @Override
        public ChatResponse doChat(ChatRequest chatRequest) {
            requests.add(chatRequest);
            return ChatResponse.builder().aiMessage(AiMessage.from(LLM_ANSWER)).build();
        }
    }
}
