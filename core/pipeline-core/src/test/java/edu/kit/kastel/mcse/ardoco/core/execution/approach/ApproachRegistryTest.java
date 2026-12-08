/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;

/**
 * Tests the registry. The test descriptors are registered in {@code approach-registry-test/META-INF/services} instead of the regular {@code META-INF/services},
 * so that modules using
 * the test-jar of pipeline-core do not discover them.
 */
class ApproachRegistryTest {
    private static final String SERVICE_ROOT = "approach-registry-test/";

    @Test
    void discoversRegisteredDescriptors() throws Exception {
        ApproachRegistry registry;
        try (var classLoader = testServiceClassLoader()) {
            registry = ApproachRegistry.load(classLoader);
        }

        assertThat(registry.names()).contains("test-example", "test-minimal");
        assertThat(registry.find("test-example").orElseThrow().type()).isEqualTo(ExampleApproachDescriptor.class);
        assertThat(registry.find("test-minimal").orElseThrow().fields()).isEmpty();
        assertThat(registry.find("unknown")).isEmpty();
    }

    @Test
    void sortsApproachesByName() {
        var registry = ApproachRegistry.of(List.of(MinimalApproachDescriptor.class, ExampleApproachDescriptor.class));

        assertThat(registry.names()).containsExactly("test-example", "test-minimal");
    }

    @Test
    void doesNotDiscoverTestDescriptorsByDefault() {
        assertThat(ApproachRegistry.load().names()).doesNotContain("test-example", "test-minimal");
    }

    @Test
    void createsFreshInstances() {
        var definition = ApproachRegistry.of(List.of(ExampleApproachDescriptor.class)).find("test-example").orElseThrow();

        assertThat(definition.newInstance()).isInstanceOf(ExampleApproachDescriptor.class).isNotSameAs(definition.newInstance());
    }

    @Test
    void rejectsDuplicateApproachNames() {
        assertThatThrownBy(() -> ApproachRegistry.of(List.of(ExampleApproachDescriptor.class, DuplicateName.class))).isInstanceOfSatisfying(
                InvalidApproachException.class, e -> assertThat(e.problems()).singleElement()
                        .asString()
                        .contains("duplicate approach name 'test-example'")
                        .contains(DuplicateName.class.getName()));
    }

    @Test
    void collectsProblemsOfAllDescriptors() {
        assertThatThrownBy(() -> ApproachRegistry.of(List.of(MissingAnnotation.class, ExampleApproachDescriptor.class, DuplicateName.class)))
                .isInstanceOfSatisfying(InvalidApproachException.class, e -> assertThat(e.problems()).hasSize(2));
    }

    private URLClassLoader testServiceClassLoader() {
        URL root = Objects.requireNonNull(getClass().getClassLoader().getResource(SERVICE_ROOT), SERVICE_ROOT);
        return new URLClassLoader(new URL[] { root }, getClass().getClassLoader());
    }

    @Approach(name = "test-example", description = "Same name as the example")
    public static class DuplicateName implements ApproachDescriptor {
        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            throw new UnsupportedOperationException();
        }
    }

    public static class MissingAnnotation implements ApproachDescriptor {
        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            throw new UnsupportedOperationException();
        }
    }
}
