/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.execution.approach;

import java.nio.file.Path;
import java.util.function.UnaryOperator;

import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import com.google.auto.service.AutoService;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.Approach;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachDescriptor;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Input;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.InputKind;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.Parameter;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.informants.ArtemisEmbeddingCredentials;
import edu.kit.kastel.mcse.ardoco.tlr.execution.ArtemisInExArch;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ModelInputs;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmArchitecturePrompt;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCredentials;

/**
 * Descriptor of {@link ArtemisInExArch}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "artemis-exarch", description = "Recovers trace links between architecture documentation and code via an architecture model that an LLM extracts from the documentation (ExArch), finding its components in the text with LLM-based named entity recognition (ArTEMiS; calls LLMs)")
public final class ArtemisInExArchDescriptor implements ApproachDescriptor {
    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.CODE)
    private Path code;

    @Parameter(name = "exarch-llm", description = "LLM that extracts the architecture (ExArch)")
    private LargeLanguageModel exarchLlm;

    @Parameter(name = "ner-llm", description = "LLM that recognizes the components in the documentation (ArTEMiS)")
    private LargeLanguageModel nerLlm;

    private final UnaryOperator<String> environment;

    /**
     * Creates a descriptor that reads the LLM credentials from {@link LlmCredentials#ENVIRONMENT}.
     */
    public ArtemisInExArchDescriptor() {
        this(LlmCredentials.ENVIRONMENT);
    }

    ArtemisInExArchDescriptor(UnaryOperator<String> environment) {
        this.environment = environment;
    }

    @Override
    public ImmutableList<String> validate() {
        return LlmCredentials.check(environment, exarchLlm, nerLlm);
    }

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        ImmutableList<String> embeddingProblems = ArtemisEmbeddingCredentials.check(configs, environment);
        if (embeddingProblems.notEmpty()) {
            throw new IllegalArgumentException(embeddingProblems.makeString(System.lineSeparator()));
        }
        var runner = new ArtemisInExArch(projectName);
        runner.setUp(documentation.toFile(), ModelInputs.code(code), configs, outputDirectory.toFile(), exarchLlm,
                LlmArchitecturePrompt.EXTRACT_FROM_ARCHITECTURE, null, LlmArchitecturePrompt.Features.PACKAGES, null, nerLlm);
        return runner;
    }
}
