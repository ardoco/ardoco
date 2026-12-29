/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies;

import java.util.List;
import java.util.function.Supplier;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;

/**
 * The ArTEMiS named entity recognition strategies that approach descriptors offer, each with the model it links the recognized entities to.
 */
public enum ArtemisNerStrategyChoice {
    /** Components of the architecture model ({@link ComponentArtemisNerStrategy}). */
    COMPONENT(true, ComponentArtemisNerStrategy::new),
    /** Classes of the code ({@link ClassArtemisNerStrategy}). */
    CLASS(false, ClassArtemisNerStrategy::new),
    /** Data files of the code ({@link DatafileArtemisNerStrategy}). */
    DATAFILE(false, DatafileArtemisNerStrategy::new);

    private final boolean requiresArchitectureModel;
    private final Supplier<ArtemisNerStrategy> factory;

    ArtemisNerStrategyChoice(boolean requiresArchitectureModel, Supplier<ArtemisNerStrategy> factory) {
        this.requiresArchitectureModel = requiresArchitectureModel;
        this.factory = factory;
    }

    /**
     * Returns whether the strategy needs an architecture model (otherwise it needs code): its entities are linked to the elements of that model.
     *
     * @return true if the strategy needs an architecture model, false if it needs code
     */
    public boolean requiresArchitectureModel() {
        return this.requiresArchitectureModel;
    }

    /**
     * Creates a new instance of the strategy.
     *
     * @return the strategy
     */
    public ArtemisNerStrategy create() {
        return this.factory.get();
    }

    /**
     * Creates the given strategies, each once, in the given order.
     *
     * @param choices the chosen strategies
     * @return the strategies
     */
    public static List<ArtemisNerStrategy> createAll(List<ArtemisNerStrategyChoice> choices) {
        return Lists.immutable.ofAll(choices).distinct().collect(ArtemisNerStrategyChoice::create).castToList();
    }

    /**
     * Checks that strategies are chosen and that the inputs they need are given.
     *
     * @param choices      the chosen strategies
     * @param hasModel     whether an architecture model is given
     * @param hasCode      whether code is given
     * @param modelOptions how the architecture model is named in messages, e.g., its option names
     * @param codeOptions  how the code is named in messages, e.g., its option names
     * @return the problems; empty if the inputs fit the strategies
     */
    public static ImmutableList<String> checkInputs(List<ArtemisNerStrategyChoice> choices, boolean hasModel, boolean hasCode, String modelOptions,
            String codeOptions) {
        MutableList<String> problems = Lists.mutable.empty();
        if (!hasModel && !hasCode) {
            problems.add("At least one of " + modelOptions + " and " + codeOptions + " is required");
        }
        if (choices.isEmpty()) {
            problems.add("At least one NER strategy is required");
        }
        Lists.immutable.ofAll(choices)
                .distinct()
                .reject(choice -> choice.requiresArchitectureModel ? hasModel : hasCode)
                .collect(choice -> "NER strategy " + choice + " needs " + (choice.requiresArchitectureModel ?
                        "an architecture model (" + modelOptions + ")" :
                        "code (" + codeOptions + ")"))
                .into(problems);
        return problems.toImmutable();
    }
}
