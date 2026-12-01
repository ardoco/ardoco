/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConfigurationLoaderTest {
    private final ConfigurationLoader loader = new ConfigurationLoader(() -> Sets.immutable.of("Known::first", "Known::second"));

    @TempDir
    private Path directory;

    @Test
    void parsesEntriesAndSkipsBlankLines() {
        var configuration = loader.parse(List.of("Known::first=2", "", "   ", "Other::text=a=b", "Known::second="), "test");

        assertThat(configuration.castToSortedMap()).containsExactlyEntriesOf(new TreeMap<>(Map.of("Known::first", "2", "Other::text", "a=b", "Known::second",
                "")));
    }

    @Test
    void rejectsLineWithoutSeparator() {
        var lines = List.of("Known::first=2", "Known::second");

        assertThatThrownBy(() -> loader.parse(lines, "test")).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("test:2")
                .hasMessageContaining("Known::second");
    }

    @Test
    void rejectsMalformedKeys() {
        for (String line : List.of("=1", " Known::first=1", "Known::first =1", "Known first=1", "# comment = 1")) {
            var lines = List.of(line);
            assertThatThrownBy(() -> loader.parse(lines, "test")).as(line).isInstanceOf(InvalidInputException.class).hasMessageContaining("test:1");
        }
    }

    @Test
    void rejectsDuplicateKeysInFile() {
        var lines = List.of("Known::first=1", "Known::first=2");

        assertThatThrownBy(() -> loader.parse(lines, "test")).isInstanceOf(InvalidInputException.class).hasMessageContaining("duplicate");
    }

    @Test
    void overridesTakePrecedenceOverFile() throws IOException {
        Path file = write("config.txt", "Known::first=1", "Known::second=x");

        var configuration = loader.load(file, List.of("Known::second=y", "Other::value=3", "Other::value=4"));

        assertThat(configuration.get("Known::first")).isEqualTo("1");
        assertThat(configuration.get("Known::second")).isEqualTo("y");
        assertThat(configuration.get("Other::value")).isEqualTo("4");
        assertThat(configuration).hasSize(3);
    }

    @Test
    void loadsWithoutFile() {
        assertThat(loader.load(null, List.of())).isEmpty();
        assertThat(loader.load(null, List.of("Known::first=5")).get("Known::first")).isEqualTo("5");
    }

    @Test
    void rejectsMalformedOverride() {
        var overrides = List.of("Known::first");

        assertThatThrownBy(() -> loader.load(null, overrides)).isInstanceOf(InvalidInputException.class).hasMessageContaining("Known::first");
    }

    @Test
    void rejectsMissingFile() {
        Path missing = directory.resolve("missing.txt");
        List<String> overrides = List.of();

        assertThatThrownBy(() -> loader.load(missing, overrides)).isInstanceOf(InvalidInputException.class).hasMessageContaining("missing.txt");
    }

    @Test
    void rejectsMalformedFileWithLineNumber() throws IOException {
        Path file = write("config.txt", "Known::first=1", "", "nonsense");

        List<String> overrides = List.of();

        assertThatThrownBy(() -> loader.load(file, overrides)).isInstanceOf(InvalidInputException.class).hasMessageContaining(file + ":3");
    }

    @Test
    void reportsUnknownKeys() {
        var configuration = SortedMaps.immutable.of("Known::first", "1", "Unknown::b", "2", "Unknown::a", "3");

        assertThat(loader.unknownKeys(configuration)).containsExactly("Unknown::a", "Unknown::b");
    }

    @Test
    void knowsKeysOfFieldsWithoutDefaultConfiguration() {
        // ArtemisConnectionInformant is abstract and its subclasses have no default configuration
        var configurationLoader = new ConfigurationLoader(ConfigurationHelper::getConfigurationKeys);
        var configuration = SortedMaps.immutable.of("ArtemisConnectionInformant::embeddingPlatform", "BIFROST",
                "ArtemisConnectionInformant::embeddingModelName", "openai/text-embedding-3-large", "ArtemisConnectionInformant::embeddingModel", "x");

        assertThat(ConfigurationHelper.getDefaultConfigurationOptions().containsKey("ArtemisConnectionInformant::embeddingPlatform")).isFalse();
        assertThat(configurationLoader.unknownKeys(configuration)).containsExactly("ArtemisConnectionInformant::embeddingModel");
    }

    @Test
    void doesNotComputeKeysForEmptyConfiguration() {
        var failingLoader = new ConfigurationLoader(() -> {
            throw new AssertionError("keys must not be computed");
        });

        assertThat(failingLoader.unknownKeys(SortedMaps.immutable.empty())).isEmpty();
    }

    private Path write(String fileName, String... lines) throws IOException {
        return Files.write(directory.resolve(fileName), List.of(lines), StandardCharsets.UTF_8);
    }
}
