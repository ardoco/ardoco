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
import edu.kit.kastel.mcse.ardoco.tlr.execution.ExArch;
import edu.kit.kastel.mcse.ardoco.tlr.models.agents.ModelInputs;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LargeLanguageModel;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmArchitecturePrompt;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCredentials;

/**
 * Descriptor of {@link ExArch}.
 */
@AutoService(ApproachDescriptor.class)
@Approach(name = "exarch", description = "Recovers trace links between architecture documentation and code via an architecture model that an LLM extracts from the documentation (ExArch; calls an LLM)")
public final class ExArchDescriptor implements ApproachDescriptor {
    @Input(InputKind.TEXT)
    private Path documentation;

    @Input(InputKind.CODE)
    private Path code;

    @Parameter(name = "llm", description = "LLM that extracts the architecture")
    private LargeLanguageModel llm;

    private final UnaryOperator<String> environment;

    /**
     * Creates a descriptor that reads the LLM credentials from {@link LlmCredentials#ENVIRONMENT}.
     */
    public ExArchDescriptor() {
        this(LlmCredentials.ENVIRONMENT);
    }

    ExArchDescriptor(UnaryOperator<String> environment) {
        this.environment = environment;
    }

    @Override
    public ImmutableList<String> validate() {
        return LlmCredentials.check(environment, llm);
    }

    @Override
    public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
        var runner = new ExArch(projectName);
        runner.setUp(documentation.toFile(), ModelInputs.code(code), configs, outputDirectory.toFile(), llm, LlmArchitecturePrompt.EXTRACT_FROM_ARCHITECTURE,
                null, LlmArchitecturePrompt.Features.PACKAGES, null);
        return runner;
    }
}
