/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.eclipse.collections.api.factory.Sets;
import org.eclipse.collections.api.factory.SortedMaps;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import edu.kit.kastel.mcse.ardoco.core.execution.approach.ApproachRegistry;

/**
 * Tests the approach commands with the {@link TestDescriptors}; no ARDoCo pipeline is run.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApproachCommandTest {
    private final ApproachRegistry registry = ApproachRegistry.of(List.of(TestDescriptors.RecordingDescriptor.class, TestDescriptors.FailingDescriptor.class,
            TestDescriptors.ValidatingDescriptor.class));

    @TempDir
    private Path directory;

    private Path documentation;
    private Path output;
    private StringWriter out = new StringWriter();
    private StringWriter err = new StringWriter();

    @BeforeEach
    void createInputs() throws IOException {
        documentation = Files.writeString(directory.resolve("doc.txt"), "The system has a server.", StandardCharsets.UTF_8);
        output = directory.resolve("out");
    }

    @Test
    void topLevelHelpListsApproaches() {
        assertThat(run("--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(out.toString()).contains("test-recording", "Records its inputs and parameters", "test-failing", "config");
    }

    @Test
    void helpShowsOptionsFromFields() {
        assertThat(run("test-recording", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);

        String help = out.toString();
        assertThat(help.replaceAll("\\s+", " ")).contains("Records its inputs and parameters (100% test)", "-d, --documentation=<file>", "-m, --model=<file>",
                "--model-format=<format>", "(choices: PCM, UML, COMPONENT_LISTING; case-insensitive)", "-c, --code=<path>", "--strategy=<strategy>",
                "(choices: FAST, THOROUGH, RANDOM; case-insensitive)", "--fallback=<fallback>", "repeatable, comma-separated", "(default: FAST)",
                "(default: 3)", "(default: 0.5)", "(default: false)", "-n, --name=<project>", "-o, --output=<directory>", "--config=<file>", "-C=<key=value>",
                "--verbose", "-h, --help").doesNotContain("ACM", "--version");
        String options = help.substring(help.indexOf("Records its inputs"));
        assertThat(options.indexOf("--documentation")).isLessThan(options.indexOf("--strategy"));
        assertThat(options.indexOf("--strategy")).isLessThan(options.indexOf("--name"));
    }

    @Test
    void passesParsedValuesToDescriptor() throws IOException {
        Path code = Files.createDirectory(directory.resolve("code"));
        Path model = Files.writeString(directory.resolve("model.uml"), "<uml/>", StandardCharsets.UTF_8);

        int exitCode = runApproach("test-recording", "-d", documentation.toString(), "-m", model.toString(), "--model-format", "uml", "-c", code.toString(),
                "--strategy", "thorough", "--fallback", "fast,Random", "--fallback", "THOROUGH", "--labels", "a,b", "--iterations", "5", "--threshold", "0.25",
                "--flag", "--label", "x", "-C", "Known::key=1");

        assertThat(exitCode).as(err.toString()).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(values()).contains("project=test", "documentation=" + documentation.toAbsolutePath(), "model=ArchitectureInput[file=" + model
                .toAbsolutePath() + ", format=UML]", "code=" + code.toAbsolutePath(), "strategy=THOROUGH", "fallback=[FAST, RANDOM, THOROUGH]", "labels=[a, b]",
                "iterations=5", "threshold=0.25", "flag=true", "label=x", "configs={Known::key=1}");
        assertThat(out.toString()).contains("Results written to " + output.toAbsolutePath() + ":", TestDescriptors.VALUES_FILE, "traceLinks_test.txt");
        assertThat(err.toString()).doesNotContain("Warning");
    }

    @Test
    void keepsDefaultsOfOmittedOptions() throws IOException {
        int exitCode = runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast");

        assertThat(exitCode).as(err.toString()).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(values()).contains("model=null", "code=null", "fallback=[FAST]", "labels=[]", "iterations=3", "threshold=0.5", "flag=false", "label=null",
                "configs={}");
    }

    @Test
    void acceptsCodeModelFile() throws IOException {
        Path codeModel = Files.writeString(directory.resolve("codeModel.acm"), "{}", StandardCharsets.UTF_8);

        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "-c", codeModel.toString())).isEqualTo(
                ArdocoCli.EXIT_SUCCESS);
        assertThat(values()).contains("code=" + codeModel.toAbsolutePath());
    }

    @Test
    void readsConfigurationFileAndOverrides() throws IOException {
        Path config = Files.write(directory.resolve("config.txt"), List.of("Known::key=1", "Other::key=2"), StandardCharsets.UTF_8);

        int exitCode = runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "--config", config.toString(), "-C", "Other::key=3");

        assertThat(exitCode).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(values()).contains("configs={Known::key=1, Other::key=3}");
        assertThat(err.toString()).contains("Warning: unknown configuration key 'Other::key'").doesNotContain("'Known::key'");
    }

    @Test
    void missingRequiredParameterExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", documentation.toString())).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--strategy", "ardoco test-recording --help");
        assertThat(output).doesNotExist();
    }

    @Test
    void missingRequiredInputExitsWithTwo() {
        assertThat(runApproach("test-recording", "--strategy", "fast")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--documentation");
    }

    @Test
    void missingCommonOptionExitsWithTwo() {
        assertThat(run("test-recording", "-d", documentation.toString(), "--strategy", "fast", "-n", "test")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--output");
    }

    @Test
    void unknownEnumValueExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "slow")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("'slow' is not one of FAST, THOROUGH, RANDOM");

        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "--fallback", "fast,slow")).isEqualTo(
                ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("'slow'");
    }

    @Test
    void invalidNumberExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "--iterations", "many")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--iterations");
    }

    @Test
    void missingFileExitsWithTwo() {
        Path missing = directory.resolve("missing.txt");

        assertThat(runApproach("test-recording", "-d", missing.toString(), "--strategy", "fast")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Documentation " + missing.toAbsolutePath() + " does not exist or is not a readable file");
        assertThat(output).doesNotExist();
    }

    @Test
    void directoryAsDocumentationExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", directory.toString(), "--strategy", "fast")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Documentation");
    }

    @Test
    void codeFileWithoutCodeModelExtensionExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "-c", documentation.toString())).isEqualTo(
                ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("must be a directory or a code model file (.acm)");
    }

    @Test
    void modelWithoutFormatExitsWithTwo() throws IOException {
        Path model = Files.writeString(directory.resolve("model.repository"), "<pcm/>", StandardCharsets.UTF_8);

        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "-m", model.toString())).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("Missing --model-format");
    }

    @Test
    void formatWithoutModelExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "--model-format", "pcm")).isEqualTo(
                ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("--model-format requires -m/--model");
    }

    @Test
    void codeModelFormatIsRejectedForArchitectureModel() throws IOException {
        Path model = Files.writeString(directory.resolve("model.repository"), "<pcm/>", StandardCharsets.UTF_8);

        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "-m", model.toString(), "--model-format", "acm"))
                .isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("'acm' is not one of PCM, UML, COMPONENT_LISTING");
    }

    @Test
    void malformedConfigurationExitsWithTwo() {
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "-C", "nonsense")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("malformed configuration entry 'nonsense'");
        assertThat(output).doesNotExist();
    }

    @Test
    void outputFileExitsWithTwo() throws IOException {
        Files.writeString(output, "", StandardCharsets.UTF_8);

        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("is not a writable directory");
    }

    @Test
    void invalidInputDetectedByTheRunnerExitsWithTwo() {
        assertThat(runApproach("test-failing", "-d", documentation.toString(), "--failure", "INVALID_INPUT")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("broken input", "ardoco test-failing --help");
        assertThat(out.toString()).isEmpty();
        assertThat(output).as("no output directory is left behind by an input error").doesNotExist();
    }

    @Test
    void problemsReportedByTheDescriptorExitWithTwo() {
        assertThat(runApproach("test-validating", "-d", documentation.toString(), "--strategy", "random")).isEqualTo(ArdocoCli.EXIT_USAGE);
        assertThat(err.toString()).contains("At least one of --model and --code is required", "Strategy RANDOM requires --code",
                "ardoco test-validating --help");
        assertThat(out.toString()).isEmpty();
        assertThat(output).doesNotExist();
    }

    @Test
    void validValuesPassTheDescriptorsValidation() throws IOException {
        Path code = Files.createDirectory(directory.resolve("code"));

        assertThat(runApproach("test-validating", "-d", documentation.toString(), "--strategy", "random", "-c", code.toString())).as(err.toString())
                .isEqualTo(ArdocoCli.EXIT_SUCCESS);
    }

    @Test
    void failuresOfTheRunnerExitWithOne() {
        for (TestDescriptors.Failure failure : TestDescriptors.Failure.values()) {
            if (failure == TestDescriptors.Failure.INVALID_INPUT) {
                continue;
            }
            assertThat(runApproach("test-failing", "-d", documentation.toString(), "--failure", failure.name())).as(failure.name())
                    .isEqualTo(ArdocoCli.EXIT_FAILURE);
            assertThat(err.toString()).as(failure.name()).contains("Error: ");
            assertThat(out.toString()).as(failure.name()).isEmpty();
        }
    }

    @Test
    void unreadableSubdirectoryInOutputDirectoryDoesNotFailTheRun() throws IOException {
        Path subdirectory = Files.createDirectories(output.resolve("locked"));
        Files.writeString(subdirectory.resolve("file.txt"), "x", StandardCharsets.UTF_8);
        try {
            Set<PosixFilePermission> none = Set.of();
            Files.setPosixFilePermissions(subdirectory, none);
        } catch (UnsupportedOperationException e) {
            Assumptions.abort("No POSIX permissions");
        }
        try {
            Assumptions.assumeFalse(Files.isReadable(subdirectory), "Permissions have no effect (e.g., running as root)");

            assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast")).as(err.toString())
                    .isEqualTo(ArdocoCli.EXIT_SUCCESS);
            assertThat(out.toString()).contains(TestDescriptors.VALUES_FILE).doesNotContain("locked");
        } finally {
            Files.setPosixFilePermissions(subdirectory, PosixFilePermissions.fromString("rwx------"));
        }
    }

    @Test
    void runWithoutResultFilesExitsWithOne() {
        assertThat(runApproach("test-failing", "-d", documentation.toString(), "--failure", "NO_FILES")).isEqualTo(ArdocoCli.EXIT_FAILURE);
        assertThat(err.toString()).contains("wrote no result files to " + output.toAbsolutePath());
        assertThat(out.toString()).isEmpty();
    }

    @Test
    void createsNewDescriptorPerRun() throws IOException {
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast", "--label", "first")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(runApproach("test-recording", "-d", documentation.toString(), "--strategy", "fast")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
        assertThat(values()).contains("label=null");
    }

    @Test
    void registersDiscoveredApproaches() {
        assertThat(ApproachRegistry.load().names()).contains("swattr", "arcotl", "transarc", "ardocode", "inconsistency");

        var cli = new ArdocoCli(new PrintWriter(out), new PrintWriter(err), ApproachRegistry::load, SortedMaps.immutable::empty, Sets.immutable::empty);
        assertThat(cli.run("transarc", "--help")).isEqualTo(ArdocoCli.EXIT_SUCCESS);
    }

    private int runApproach(String... args) {
        List<String> arguments = new ArrayList<>(Arrays.asList(args));
        arguments.addAll(List.of("-n", "test", "-o", output.toString()));
        return run(arguments.toArray(String[]::new));
    }

    private int run(String... args) {
        out = new StringWriter();
        err = new StringWriter();
        return new ArdocoCli(new PrintWriter(out), new PrintWriter(err), () -> registry, SortedMaps.immutable::empty, () -> Sets.immutable.of("Known::key"))
                .run(args);
    }

    private List<String> values() throws IOException {
        return Files.readAllLines(output.resolve(TestDescriptors.VALUES_FILE), StandardCharsets.UTF_8);
    }
}
