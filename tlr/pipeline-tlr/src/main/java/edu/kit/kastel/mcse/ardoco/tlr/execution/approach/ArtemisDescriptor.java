/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;

import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;

import com.google.auto.service.AutoService;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Parameter;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.informants.ArtemisEmbeddingCredentials;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategyChoice;
import edu.kit.kastel.mcse.ardoco.tlr.execution.Artemis;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ModelInputs;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCredentials;

/**
 * Descriptor of {@link Artemis}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "artemis", description = "Recovers trace links between architecture documentation and architecture model and/or code via LLM-based named entity recognition (ArTEMiS; calls an LLM)")
public final class ArtemisDescriptor implements ApproachDescriptor {
    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.ARCHITECTURE_MODEL)
    private @Nullable ArchitectureInput model;

    @Input(InputKind.CODE)
    private @Nullable Path code;

    @Parameter(name = "llm", description = "LLM that recognizes the named entities in the documentation")
    private LargeLanguageModel llm;

    @Parameter(name = "ner-strategy", description = "Entities to recognize: COMPONENT needs the architecture model, CLASS and DATAFILE need the code")
    private List<ArtemisNerStrategyChoice> strategies;

    private final UnaryOperator<String> environment;

    /**
     * Creates a descriptor that reads the LLM credentials from {@link LlmCredentials#ENVIRONMENT}.
     */
    public ArtemisDescriptor() {
        this(LlmCredentials.ENVIRONMENT);
    }

    ArtemisDescriptor(UnaryOperator<String> environment) {
        this.environment = environment;
    }

    @Override
    public ImmutableList<String> validate() {
        return ArtemisNerStrategyChoice.checkInputs(strategies, model != null, code != null, options(InputKind.ARCHITECTURE_MODEL), options(InputKind.CODE))
                .newWithAll(LlmCredentials.check(environment, llm));
    }

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        ImmutableList<String> embeddingProblems = ArtemisEmbeddingCredentials.check(configs, environment);
        if (embeddingProblems.notEmpty()) {
            throw new IllegalArgumentException(embeddingProblems.makeString(System.lineSeparator()));
        }
        var runner = new Artemis(projectName);
        runner.setUp(documentation.toFile(), model == null ? null : ModelInputs.architecture(model.file(), model.format()), code == null ?
                null :
                ModelInputs.code(code), configs, outputDirectory.toFile(), llm, ArtemisNerStrategyChoice.createAll(strategies));
        return runner;
    }

    private static String options(InputKind inputKind) {
        return String.join("/", inputKind.optionNames());
    }
}
