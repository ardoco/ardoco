/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.api.models;

import java.util.ArrayList;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the id of an {@link ArchitectureComponentModel}, which wraps another architecture model.
 */
class ArchitectureComponentModelTest {

    @Test
    @DisplayName("A component model has its own id, not the id of the model it wraps")
    void componentModelKeepsItsOwnId() {
        ArchitectureModelWithComponentsAndInterfaces base = new ArchitectureModelWithComponentsAndInterfaces(new ArrayList<>());

        ArchitectureComponentModel componentModel = new ArchitectureComponentModel(base);

        Assertions.assertNotEquals(base.getId(), componentModel.getId());
    }

    @Test
    @DisplayName("A component model created with an id returns that id")
    void componentModelReturnsTheGivenId() {
        ArchitectureModelWithComponentsAndInterfaces base = new ArchitectureModelWithComponentsAndInterfaces("base-model-id", new ArrayList<>());

        ArchitectureComponentModel componentModel = new ArchitectureComponentModel("component-model-id", base);

        Assertions.assertEquals("component-model-id", componentModel.getId());
        Assertions.assertEquals("base-model-id", base.getId());
    }
}
