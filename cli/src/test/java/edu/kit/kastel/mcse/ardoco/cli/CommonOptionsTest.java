/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CommonOptionsTest {
    @TempDir
    private Path directory;

    @Test
    void parsesAllOptions() {
        var options = parse("-n", "mediastore", "-o", "out", "--config", "config.txt", "-C", "A::a=1", "-C", "B::b=2", "--verbose");

        assertThat(options.projectName()).isEqualTo("mediastore");
        assertThat(options.outputDirectory()).isEqualTo(Path.of("out"));
        assertThat(options.configFile()).isEqualTo(Path.of("config.txt"));
        assertThat(options.overrides()).containsExactly("A::a=1", "B::b=2");
        assertThat(options.verbose()).isTrue();
    }

    @Test
    void parsesLongNames() {
        var options = parse("--name", "teastore", "--output", "out");

        assertThat(options.projectName()).isEqualTo("teastore");
        assertThat(options.outputDirectory()).isEqualTo(Path.of("out"));
        assertThat(options.configFile()).isNull();
        assertThat(options.overrides()).isEmpty();
        assertThat(options.verbose()).isFalse();
    }

    @Test
    void requiresNameAndOutput() {
        assertThatThrownBy(() -> parse("-n", "x")).isInstanceOf(CommandLine.MissingParameterException.class).hasMessageContaining("--output");
        assertThatThrownBy(() -> parse("-o", "x")).isInstanceOf(CommandLine.MissingParameterException.class).hasMessageContaining("--name");
    }

    @Test
    void rejectsBlankName() {
        var options = parse("-n", " ", "-o", "out");

        assertThatThrownBy(options::projectName).isInstanceOf(InvalidInputException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "team/teastore", "..", "../x", "a..b", "a\\b", "a:b", "a<b", "a>b", "a\"b", "a|b", "a?b", "a*b", "a\nb", "a\u0000b" })
    void rejectsNamesInvalidInFileNames(String name) {
        var options = parse("-n", name, "-o", "out");

        assertThatThrownBy(options::projectName).isInstanceOf(InvalidInputException.class).hasMessageContaining("cannot be used in file names");
    }

    @Test
    void acceptsValidName() {
        assertThat(parse("-n", "TeaStore-2", "-o", "out").projectName()).isEqualTo("TeaStore-2");
        assertThat(parse("-n", "my project_1.0", "-o", "out").projectName()).isEqualTo("my project_1.0");
    }

    @Test
    void createsMissingOutputDirectory() {
        Path output = directory.resolve("a").resolve("b");
        var options = parse("-n", "x", "-o", output.toString());

        assertThat(options.createOutputDirectory()).isEqualTo(output).isDirectory();
        assertThat(options.createOutputDirectory()).isEqualTo(output);
    }

    @Test
    void rejectsFileAsOutputDirectory() throws IOException {
        Path file = Files.createFile(directory.resolve("file.txt"));
        var options = parse("-n", "x", "-o", file.toString());

        assertThatThrownBy(options::createOutputDirectory).isInstanceOf(InvalidInputException.class).hasMessageContaining("file.txt");
    }

    private CommonOptions parse(String... args) {
        var options = new CommonOptions();
        var spec = CommandSpec.create();
        options.addTo(spec);
        new CommandLine(spec).parseArgs(args);
        return options;
    }
}
