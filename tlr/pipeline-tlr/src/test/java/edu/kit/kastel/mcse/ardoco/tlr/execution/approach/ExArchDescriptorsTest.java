/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDefinition;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachField;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;

/**
 * Checks the descriptors of ExArch and ArTEMiS in ExArch: registration, options, and validation. Their runners create the chat models while they are set up,
 * which needs credentials, so {@code create} is not called; no LLM is called.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExArchDescriptorsTest {
    private static final Map<String, String> CREDENTIALS = Map.of("OPENAI_API_KEY", "test-key");

    private final ApproachRegistry registry = ApproachRegistry.load();

    @Test
    void exarchDeclaresInputsAndParameters() {
        ApproachDefinition definition = definition("exarch", ExArchDescriptor.class);

        assertThat(definition.parameters().collect(ApproachField::name)).containsExactly("llm");
        assertRequiredLlm(definition.field("llm").orElseThrow());
    }

    @Test
    void artemisExarchDeclaresInputsAndParameters() {
        ApproachDefinition definition = definition("artemis-exarch", ArtemisInExArchDescriptor.class);

        assertThat(definition.parameters().collect(ApproachField::name)).containsExactly("exarch-llm", "ner-llm");
        assertRequiredLlm(definition.field("exarch-llm").orElseThrow());
        assertRequiredLlm(definition.field("ner-llm").orElseThrow());
    }

    @Test
    void acceptsCredentials() {
        assertThat(exarch(CREDENTIALS).validate()).isEmpty();
        assertThat(artemisExarch(Map.of("OPENAI_API_KEY", "test-key", "OLLAMA_HOST", "http://localhost:11434", "OLLAMA_MODEL_NAME", "llama"),
                LargeLanguageModel.OLLAMA_GENERIC).validate()).isEmpty();
    }

    @Test
    void reportsMissingCredentials() {
        assertThat(exarch(Map.of()).validate()).singleElement().asString().contains("OPENAI_API_KEY", "GPT_4_1");
        assertThat(artemisExarch(CREDENTIALS, LargeLanguageModel.OLLAMA_GENERIC).validate()).hasSize(2)
                .anySatisfy(problem -> assertThat(problem).contains("OLLAMA_HOST"))
                .anySatisfy(problem -> assertThat(problem).contains("OLLAMA_MODEL_NAME"));
    }

    private ApproachDescriptor exarch(Map<String, String> environment) {
        ApproachDefinition definition = definition("exarch", ExArchDescriptor.class);
        ApproachDescriptor descriptor = new ExArchDescriptor(environment::get);
        setInputs(definition, descriptor);
        definition.field("llm").orElseThrow().set(descriptor, LargeLanguageModel.GPT_4_1);
        return descriptor;
    }

    private ApproachDescriptor artemisExarch(Map<String, String> environment, LargeLanguageModel nerLlm) {
        ApproachDefinition definition = definition("artemis-exarch", ArtemisInExArchDescriptor.class);
        ApproachDescriptor descriptor = new ArtemisInExArchDescriptor(environment::get);
        setInputs(definition, descriptor);
        definition.field("exarch-llm").orElseThrow().set(descriptor, LargeLanguageModel.GPT_4_1);
        definition.field("ner-llm").orElseThrow().set(descriptor, nerLlm);
        return descriptor;
    }

    private void setInputs(ApproachDefinition definition, ApproachDescriptor descriptor) {
        definition.input(InputKind.TEXT).orElseThrow().set(descriptor, Path.of("doc.txt"));
        definition.input(InputKind.CODE).orElseThrow().set(descriptor, Path.of("code"));
    }

    private ApproachDefinition definition(String name, Class<? extends ApproachDescriptor> type) {
        ApproachDefinition definition = registry.find(name).orElseThrow();
        assertThat(definition.type()).isEqualTo(type);
        assertThat(definition.inputs().collect(ApproachField::inputKind)).containsExactly(InputKind.TEXT, InputKind.CODE);
        assertThat(definition.inputs().allSatisfy(ApproachField::isRequired)).isTrue();
        return definition;
    }

    private void assertRequiredLlm(ApproachField llm) {
        assertThat(llm.isRequired()).isTrue();
        assertThat(llm.enumConstants().castToList()).containsExactly(LargeLanguageModel.values());
    }
}
