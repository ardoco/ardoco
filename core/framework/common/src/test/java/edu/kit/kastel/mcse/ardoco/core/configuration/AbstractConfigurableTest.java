/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.Test;

class AbstractConfigurableTest {
    private static final String KEY = StringConfigurable.class.getSimpleName() + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "name";

    @Test
    void stringFieldIsApplied() {
        var configurable = new StringConfigurable();
        assertEquals("default", configurable.name);

        configurable.applyConfiguration(SortedMaps.immutable.of(KEY, "openai/gpt-4o-mini"));

        assertEquals("openai/gpt-4o-mini", configurable.name);
    }

    private static final class StringConfigurable extends AbstractConfigurable {
        @Configurable
        private String name = "default";

        @Override
        protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
            // nothing to delegate
        }
    }
}
