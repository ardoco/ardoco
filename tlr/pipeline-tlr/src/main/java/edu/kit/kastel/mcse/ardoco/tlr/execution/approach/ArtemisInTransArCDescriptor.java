/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import java.nio.file.Path;
import java.util.function.UnaryOperator;

import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import com.google.auto.service.AutoService;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ArchitectureInput;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Parameter;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.informants.ArtemisEmbeddingCredentials;
import edu.kit.kastel.mcse.ardoco.tlr.execution.ArtemisInTransArC;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ModelInputs;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCredentials;

/**
 * Descriptor of {@link ArtemisInTransArC}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "artemis-transarc", description = "Recovers trace links between architecture documentation and code via the architecture model (TransArC), finding the components in the text with LLM-based named entity recognition (ArTEMiS; calls an LLM)")
public final class ArtemisInTransArCDescriptor implements ApproachDescriptor {
    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.ARCHITECTURE_MODEL)
    private ArchitectureInput model;

    @Input(InputKind.CODE)
    private Path code;

    @Parameter(name = "ner-llm", description = "LLM that recognizes the components in the documentation (ArTEMiS)")
    private LargeLanguageModel nerLlm;

    private final UnaryOperator<String> environment;

    /**
     * Creates a descriptor that reads the LLM credentials from {@link LlmCredentials#ENVIRONMENT}.
     */
    public ArtemisInTransArCDescriptor() {
        this(LlmCredentials.ENVIRONMENT);
    }

    ArtemisInTransArCDescriptor(UnaryOperator<String> environment) {
        this.environment = environment;
    }

    @Override
    public ImmutableList<String> validate() {
        return LlmCredentials.check(environment, nerLlm);
    }

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        ImmutableList<String> embeddingProblems = ArtemisEmbeddingCredentials.check(configs, environment);
        if (embeddingProblems.notEmpty()) {
            throw new IllegalArgumentException(embeddingProblems.makeString(System.lineSeparator()));
        }
        var runner = new ArtemisInTransArC(projectName);
        runner.setUp(documentation.toFile(), ModelInputs.architecture(model.file(), model.format()), ModelInputs.code(code), configs, outputDirectory.toFile(),
                nerLlm);
        return runner;
    }
}
