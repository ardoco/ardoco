/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel.CodeModelDto;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.dto.ArchitectureModelDto;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.CodeExtractor;

/**
 * Tests {@code ardoco extract}: the written files are read back as code models and architecture model DTOs.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ExtractCommandTest {
    @TempDir
    private Path directory;

    private StringWriter out = new StringWriter();
    private StringWriter err = new StringWriter();

    @BeforeEach
    void resetOutput() {
        out = new StringWriter();
        err = new StringWriter();
    }

    @Test
    void helpListsSubcommandsAndOptions() {
        assertThat(run("extract", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("code", "architecture");

        assertThat(run("extract", "code", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("-c, --code", "-o, --output", "--verbose");

        assertThat(run("extract", "architecture", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("-m, --model", "--model-format", "PCM, UML, COMPONENT_LISTING", "-o, --output");
    }

    @Test
    void extractsPcmArchitecture() throws IOException {
        Path model = copyResource("/teastore.repository");
        Path destination = directory.resolve("pcm").resolve("architecture.json");

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "pcm", "-o", destination.toString())).isEqualTo(
                ArdocoCli.EXIT_SUCCESS);

        assertThat(out.toString()).contains("written to " + destination);
        assertReadableArchitecture(destination);
    }

    @Test
    void extractsUmlArchitecture() throws IOException {
        Path model = copyResource("/teastore.uml");
        Path destination = directory.resolve("uml.json");

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "UML", "-o", destination.toString())).isEqualTo(
                ArdocoCli.EXIT_SUCCESS);

        assertReadableArchitecture(destination);
    }

    @Test
    void extractsComponentListingArchitecture() throws IOException {
        Path model = Files.writeString(directory.resolve("components.txt"), "WebUI::ui\nPersistence::db\n", StandardCharsets.UTF_8);
        Path destination = directory.resolve("listing.json");

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "COMPONENT_LISTING", "-o", destination.toString())).isEqualTo(
                ArdocoCli.EXIT_SUCCESS);

        assertReadableArchitecture(destination);
        assertThat(destination).content().contains("WebUI", "Persistence");
    }

    @Test
    void extractsCodeModel() throws IOException {
        Path code = Files.createDirectories(directory.resolve("src").resolve("org").resolve("example"));
        Files.writeString(code.resolve("Greeter.java"), "package org.example;\npublic class Greeter {\n    public String greet() { return \"hi\"; }\n}\n",
                StandardCharsets.UTF_8);
        Path destination = directory.resolve("code").resolve("model.acm");

        assertThat(run("extract", "code", "-c", directory.resolve("src").toString(), "-o", destination.toString())).isEqualTo(ArdocoCli.EXIT_SUCCESS);

        assertThat(out.toString()).contains("written to " + destination);
        assertThat(destination).isNotEmptyFile();
        CodeModel model = CodeExtractor.readInCodeModel(destination.toFile(), Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES);
        assertThat(model).isNotNull();
        assertThat(destination).content().contains("Greeter");
    }

    @Test
    void replacesExistingDestination() throws IOException {
        Path model = copyResource("/teastore.repository");
        Path destination = Files.writeString(directory.resolve("existing.json"), "old", StandardCharsets.UTF_8);

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "PCM", "-o", destination.toString())).isEqualTo(
                ArdocoCli.EXIT_SUCCESS);

        assertReadableArchitecture(destination);
        try (var files = Files.list(directory)) {
            assertThat(files.filter(file -> file.getFileName().toString().endsWith(".tmp"))).isEmpty();
        }
    }

    @Test
    void rejectsMissingCodeDirectory() {
        assertThat(run("extract", "code", "-c", directory.resolve("missing").toString(), "-o", directory.resolve("a.acm").toString())).isEqualTo(
                ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("not a readable directory");
    }

    @Test
    void rejectsCodeThatIsAFile() throws IOException {
        Path file = Files.writeString(directory.resolve("File.java"), "class File {}", StandardCharsets.UTF_8);
        assertThat(run("extract", "code", "-c", file.toString(), "-o", directory.resolve("a.acm").toString())).isEqualTo(ArdocoCli.EXIT_USAGE);
    }

    @Test
    void rejectsMissingModelFile() {
        assertThat(run("extract", "architecture", "-m", directory.resolve("missing.repository").toString(), "--model-format", "PCM", "-o", directory.resolve(
                "a.json").toString())).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("does not exist");
    }

    @Test
    void rejectsMissingOrUnknownModelFormat() throws IOException {
        Path model = copyResource("/teastore.repository");
        String output = directory.resolve("a.json").toString();
        assertThat(run("extract", "architecture", "-m", model.toString(), "-o", output)).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "ACM", "-o", output)).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(Path.of(output)).doesNotExist();
    }

    @Test
    void rejectsDestinationThatIsADirectory() throws IOException {
        Path model = copyResource("/teastore.repository");
        Path code = Files.createDirectories(directory.resolve("src"));
        Path destination = Files.createDirectories(directory.resolve("destination"));

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "PCM", "-o", destination.toString())).isEqualTo(
                ArdocoCli.EXIT_USAGE);
        assertThat(run("extract", "code", "-c", code.toString(), "-o", destination.toString())).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("is a directory");
    }

    @Test
    void rejectsParentDirectoryThatCannotBeCreated() throws IOException {
        Path model = copyResource("/teastore.repository");
        Path blocker = Files.writeString(directory.resolve("blocker"), "file", StandardCharsets.UTF_8);

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "PCM", "-o", blocker.resolve("sub").resolve("a.json").toString()))
                .isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Cannot create the directory");
    }

    @Test
    void failsOnExtractionError() throws IOException {
        Path model = Files.writeString(directory.resolve("broken.repository"), "this is not a PCM model", StandardCharsets.UTF_8);
        Path destination = directory.resolve("broken.json");

        assertThat(run("extract", "architecture", "-m", model.toString(), "--model-format", "PCM", "-o", destination.toString())).isEqualTo(
                ArdocoCli.EXIT_FAILURE);
        assertThat(err.toString()).contains("Error:");
        assertThat(destination).doesNotExist();
    }

    @Test
    void keepsDestinationIfWrittenModelIsMalformed() throws IOException {
        Path destination = Files.writeString(directory.resolve("codeModel.acm"), "previous", StandardCharsets.UTF_8);
        StringWriter extractOut = new StringWriter();
        StringWriter extractErr = new StringWriter();

        int exitCode = ExtractCommand.extract(new PrintWriter(extractOut), new PrintWriter(extractErr), "code model", destination, file -> {
            try {
                Files.writeString(file, "{\"id\":\"model\",\"content\":[", StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, CodeModelDto.class);

        assertThat(exitCode).isEqualTo(ArdocoCli.EXIT_FAILURE);
        assertThat(extractErr.toString()).contains("Error: Extracting the code model failed: the written file is incomplete or malformed");
        assertThat(extractOut.toString()).isEmpty();
        assertThat(destination).hasContent("previous");
        try (var files = Files.list(directory)) {
            assertThat(files).containsExactly(destination);
        }
    }

    private void assertReadableArchitecture(Path file) {
        assertThat(file).isNotEmptyFile();
        ArchitectureModelDto dto = JsonHandling.createObjectMapper().readValue(file.toFile(), ArchitectureModelDto.class);
        assertThat(dto.architectureItemRepository().content()).isNotEmpty();
        assertThat(dto.architectureItemRepository().repository()).isNotEmpty();
    }

    private Path copyResource(String resource) throws IOException {
        Path target = directory.resolve(new File(resource).getName());
        try (InputStream stream = Objects.requireNonNull(getClass().getResourceAsStream(resource), resource)) {
            Files.copy(stream, target);
        }
        return target;
    }

    private int run(String... args) {
        out = new StringWriter();
        err = new StringWriter();
        return new ArdocoCli(new PrintWriter(out), new PrintWriter(err), () -> ApproachRegistry.of(List.of()), () -> SortedMaps.immutable.empty(),
                Sets.immutable::empty).run(args);
    }
}
