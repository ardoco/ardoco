/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies;

import static edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategyChoice.CLASS;
import static edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategyChoice.COMPONENT;
import static edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategyChoice.DATAFILE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ArtemisNerStrategyChoiceTest {
    private static final String MODEL = "-m/--model";
    private static final String CODE = "-c/--code";

    @Test
    void createsTheStrategies() {
        assertThat(ArtemisNerStrategyChoice.createAll(List.of(DATAFILE, COMPONENT, CLASS, COMPONENT))).hasExactlyElementsOfTypes(
                DatafileArtemisNerStrategy.class, ComponentArtemisNerStrategy.class, ClassArtemisNerStrategy.class);
    }

    @Test
    void requiredModelMatchesTheMetamodelOfTheStrategy() {
        for (ArtemisNerStrategyChoice choice : ArtemisNerStrategyChoice.values()) {
            boolean expected = choice.create().getMetamodel() == Metamodel.ARCHITECTURE_WITH_COMPONENTS;
            assertThat(choice.requiresArchitectureModel()).as(choice.name()).isEqualTo(expected);
        }
    }

    @Test
    void acceptsStrategiesWithTheirInputs() {
        assertThat(ArtemisNerStrategyChoice.checkInputs(List.of(COMPONENT), true, false, MODEL, CODE)).isEmpty();
        assertThat(ArtemisNerStrategyChoice.checkInputs(List.of(CLASS, DATAFILE), false, true, MODEL, CODE)).isEmpty();
        assertThat(ArtemisNerStrategyChoice.checkInputs(List.of(COMPONENT, CLASS), true, true, MODEL, CODE)).isEmpty();
    }

    @Test
    void reportsMissingInputsOfStrategies() {
        assertThat(ArtemisNerStrategyChoice.checkInputs(List.of(COMPONENT, CLASS, CLASS), false, true, MODEL, CODE)).containsExactly(
                "NER strategy COMPONENT needs an architecture model (-m/--model)");
        assertThat(ArtemisNerStrategyChoice.checkInputs(List.of(CLASS, DATAFILE), true, false, MODEL, CODE)).containsExactly(
                "NER strategy CLASS needs code (-c/--code)", "NER strategy DATAFILE needs code (-c/--code)");
    }

    @Test
    void requiresAnInputAndAStrategy() {
        assertThat(ArtemisNerStrategyChoice.checkInputs(List.of(), false, false, MODEL, CODE)).containsExactly(
                "At least one of -m/--model and -c/--code is required", "At least one NER strategy is required");
    }
}
