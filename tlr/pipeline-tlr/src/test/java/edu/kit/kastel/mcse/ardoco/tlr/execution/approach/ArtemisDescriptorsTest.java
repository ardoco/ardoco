/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDefinition;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachField;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategyChoice;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Artemis;
import edu.kit.kastel.mcse.ardoco.tlr.execution.ArtemisInTransArC;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCache;

/**
 * Checks the descriptors of ArTEMiS and ArTEMiS in TransArC: registration, options, validation, and that they create runners that are set up. Setting up
 * these runners creates no chat model, so no credentials are needed; the runners are not run and no LLM is called.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ArtemisDescriptorsTest {
    private static final Map<String, String> CREDENTIALS = Map.of("OPENAI_API_KEY", "test-key");

    private final ApproachRegistry registry = ApproachRegistry.load();

    private Path directory;
    private Path documentation;
    private ArchitectureInput model;
    private Path codeModel;

    @BeforeAll
    void copyInputs(@TempDir Path temporaryDirectory) throws IOException {
        directory = temporaryDirectory;
        documentation = copyResource("/teastore.txt", "teastore.txt");
        model = new ArchitectureInput(copyResource("/teastore.repository", "teastore.repository"), ModelFormat.PCM);
        codeModel = copyResource("/code/teastore/codeModel.acm", "codeModel.acm");
        LlmCache.configure(Files.createDirectory(directory.resolve("cache-llm")).toString());
    }

    @Test
    void artemisDeclaresInputsAndParameters() {
        ApproachDefinition definition = definition("artemis", ArtemisDescriptor.class);

        assertThat(definition.inputs().collect(ApproachField::inputKind)).containsExactly(InputKind.TEXT, InputKind.ARCHITECTURE_MODEL, InputKind.CODE);
        assertThat(definition.inputs().collect(ApproachField::isRequired)).containsExactly(true, false, false);
        assertThat(definition.parameters().collect(ApproachField::name)).containsExactly("llm", "ner-strategy");
        assertThat(definition.parameters().allSatisfy(ApproachField::isRequired)).isTrue();
        assertThat(definition.field("ner-strategy").orElseThrow().enumConstants().castToList()).containsExactly(ArtemisNerStrategyChoice.values());
    }

    @Test
    void artemisTransarcDeclaresInputsAndParameters() {
        ApproachDefinition definition = definition("artemis-transarc", ArtemisInTransArCDescriptor.class);

        assertThat(definition.inputs().collect(ApproachField::inputKind)).containsExactly(InputKind.TEXT, InputKind.ARCHITECTURE_MODEL, InputKind.CODE);
        assertThat(definition.inputs().allSatisfy(ApproachField::isRequired)).isTrue();
        assertThat(definition.parameters().collect(ApproachField::name)).containsExactly("ner-llm");
        assertThat(definition.parameters().allSatisfy(ApproachField::isRequired)).isTrue();
    }

    @Test
    void artemisAcceptsStrategiesWithTheirInputs() {
        assertThat(artemis(CREDENTIALS, model, null, List.of(ArtemisNerStrategyChoice.COMPONENT)).validate()).isEmpty();
        assertThat(artemis(CREDENTIALS, null, codeModel, List.of(ArtemisNerStrategyChoice.CLASS, ArtemisNerStrategyChoice.DATAFILE)).validate()).isEmpty();
    }

    @Test
    void artemisRejectsStrategiesWithoutTheirInputs() {
        assertThat(artemis(CREDENTIALS, null, codeModel, List.of(ArtemisNerStrategyChoice.COMPONENT)).validate()).containsExactly(
                "NER strategy COMPONENT needs an architecture model (-m/--model)");
        assertThat(artemis(CREDENTIALS, null, null, List.of(ArtemisNerStrategyChoice.CLASS)).validate()).containsExactly(
                "At least one of -m/--model and -c/--code is required", "NER strategy CLASS needs code (-c/--code)");
    }

    @Test
    void reportsMissingCredentials() {
        assertThat(artemis(Map.of(), model, null, List.of(ArtemisNerStrategyChoice.COMPONENT)).validate()).singleElement()
                .asString()
                .contains("OPENAI_API_KEY");
        assertThat(artemisTransarc(Map.of()).validate()).singleElement().asString().contains("OPENAI_API_KEY");
        assertThat(artemisTransarc(CREDENTIALS).validate()).isEmpty();
    }

    @Test
    void artemisCreatesRunnerThatIsSetUp() throws IOException {
        ArdocoRunner runner = artemis(CREDENTIALS, model, codeModel, List.of(ArtemisNerStrategyChoice.COMPONENT, ArtemisNerStrategyChoice.CLASS)).create(
                "teastore", SortedMaps.immutable.empty(), output("artemis"));

        assertThat(runner).isInstanceOf(Artemis.class);
        assertThat(runner.isSetUp()).isTrue();
    }

    @Test
    void artemisTransarcCreatesRunnerThatIsSetUp() throws IOException {
        ArdocoRunner runner = artemisTransarc(CREDENTIALS).create("teastore", SortedMaps.immutable.empty(), output("artemis-transarc"));

        assertThat(runner).isInstanceOf(ArtemisInTransArC.class);
        assertThat(runner.isSetUp()).isTrue();
    }

    @Test
    void createRejectsMissingEmbeddingCredentials() throws IOException {
        ApproachDescriptor artemis = artemis(Map.of(), model, null, List.of(ArtemisNerStrategyChoice.COMPONENT));
        ApproachDescriptor transarc = artemisTransarc(Map.of());
        Path artemisOutput = output("artemis-missing");
        Path transarcOutput = output("transarc-missing");
        ImmutableSortedMap<String, String> noConfiguration = SortedMaps.immutable.empty();

        assertThatThrownBy(() -> artemis.create("teastore", noConfiguration, artemisOutput)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OPENAI_API_KEY")
                .hasMessageContaining("embeddings");
        assertThatThrownBy(() -> transarc.create("teastore", noConfiguration, transarcOutput)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OPENAI_API_KEY");
    }

    @Test
    void createAcceptsBifrostEmbeddingsWithTheirCredentials() throws IOException {
        var configuration = SortedMaps.immutable.of("ArtemisConnectionInformant::embeddingPlatform", "BIFROST");
        Map<String, String> bifrost = Map.of("BIFROST_URL", "http://localhost", "BIFROST_API_KEY", "key");

        ApproachDescriptor withoutBifrostCredentials = artemisTransarc(CREDENTIALS);
        Path missingOutput = output("bifrost-missing");

        assertThatThrownBy(() -> withoutBifrostCredentials.create("teastore", configuration, missingOutput)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("BIFROST_URL")
                .hasMessageContaining("BIFROST_API_KEY");
        ArdocoRunner runner = artemisTransarc(bifrost).create("teastore", configuration, output("bifrost"));

        assertThat(runner.isSetUp()).isTrue();
    }

    private ApproachDescriptor artemis(Map<String, String> environment, @Nullable ArchitectureInput architecture, @Nullable Path code,
            List<ArtemisNerStrategyChoice> strategies) {
        ApproachDefinition definition = definition("artemis", ArtemisDescriptor.class);
        ApproachDescriptor descriptor = new ArtemisDescriptor(environment::get);
        definition.input(InputKind.TEXT).orElseThrow().set(descriptor, documentation);
        definition.input(InputKind.ARCHITECTURE_MODEL).orElseThrow().set(descriptor, architecture);
        definition.input(InputKind.CODE).orElseThrow().set(descriptor, code);
        definition.field("llm").orElseThrow().set(descriptor, LargeLanguageModel.GPT_4_1);
        definition.field("ner-strategy").orElseThrow().set(descriptor, strategies);
        return descriptor;
    }

    private ApproachDescriptor artemisTransarc(Map<String, String> environment) {
        ApproachDefinition definition = definition("artemis-transarc", ArtemisInTransArCDescriptor.class);
        ApproachDescriptor descriptor = new ArtemisInTransArCDescriptor(environment::get);
        definition.input(InputKind.TEXT).orElseThrow().set(descriptor, documentation);
        definition.input(InputKind.ARCHITECTURE_MODEL).orElseThrow().set(descriptor, model);
        definition.input(InputKind.CODE).orElseThrow().set(descriptor, codeModel);
        definition.field("ner-llm").orElseThrow().set(descriptor, LargeLanguageModel.GPT_4_1);
        return descriptor;
    }

    private ApproachDefinition definition(String name, Class<? extends ApproachDescriptor> type) {
        ApproachDefinition definition = registry.find(name).orElseThrow();
        assertThat(definition.type()).isEqualTo(type);
        return definition;
    }

    private Path output(String name) throws IOException {
        return Files.createDirectories(directory.resolve("output-" + name));
    }

    private Path copyResource(String resource, String fileName) throws IOException {
        Path target = directory.resolve(fileName);
        try (InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource)) {
            Files.copy(stream, target);
        }
        return target;
    }
}
