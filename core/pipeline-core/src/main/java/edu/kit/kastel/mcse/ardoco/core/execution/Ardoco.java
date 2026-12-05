/* Licensed under MIT 2021-2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.api.InputTextData;
import edu.kit.kastel.mcse.ardoco.core.api.output.ArdocoResult;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.RunMetadataFilter;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.common.util.FilePrinter;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.data.ProjectPipelineData;
import edu.kit.kastel.mcse.ardoco.core.pipeline.Pipeline;
import tools.jackson.core.JacksonException;

/**
 * The Pipeline defines and manages the execution of agents.
 */
public final class Ardoco extends Pipeline {

    private static final Logger classLogger = LoggerFactory.getLogger(Ardoco.class);

    /** Config key read from {@link PersistenceBridge#getInstance()}'s last applied configuration; see {@link #resolveConfiguredExportDirectory}. */
    private static final String CONFIGURED_EXPORT_PATH_KEY = "PersistenceBridge::knowledgeGraphExportPath";

    private static final String CONFIGURED_EXPORT_PATH_ENV_VAR = "ARDOCO_KNOWLEDGE_GRAPH_EXPORT_PATH";

    /** Fallback export directory, relative to the current working directory, when nothing else is configured. */
    private static final String DEFAULT_EXPORT_DIRECTORY = "knowledge-graph";

    private final String projectName;

    /** Set by {@link #runAndSave} right before {@link #run()}; read and cleared by {@link #exportAndWipeKnowledgeGraph}. */
    private @Nullable File pendingKnowledgeGraphExportDirectory;

    /** Persistence settings in effect when the runner of this instance was set up; {@code null} if no runner recorded them. */
    private PersistenceBridge.@Nullable Settings settingsAtSetUp;

    /**
     * Default constructor to simplify tests that do not require the project's name. Also needed for testing configurations.
     */
    @SuppressWarnings("unused")
    private Ardoco() {
        this("");
    }

    /**
     * Creates a new instance of ARDoCo. The provided name should be the project's name and will be used to identify locations within the text where the project
     * is mentioned.
     *
     * @param projectName the project's name
     */
    public Ardoco(String projectName) {
        super("ARDoCo", new DataRepository());
        this.projectName = projectName;
        this.initDataRepository();
    }

    private void initDataRepository() {
        ProjectPipelineData projectPipelineData = new ProjectPipelineDataImpl(this.projectName);
        this.getDataRepository().addData(ProjectPipelineData.ID, projectPipelineData);
    }

    @Override
    public DataRepository getDataRepository() {
        return super.getDataRepository();
    }

    /**
     * Records the persistence settings in effect now, i.e. right after the runner applied its configuration. {@link #run()} fails if they have
     * changed by then.
     */
    public void rememberPersistenceSettings() {
        this.settingsAtSetUp = PersistenceBridge.currentSettings();
    }

    /**
     * Runs the pipeline. In knowledge-graph mode ({@code PersistenceBridge::storage=knowledgegraph}), this is the single lifecycle point
     * for both {@link #runAndSave} and a bare {@code run()} (e.g. via {@code ArdocoRunner#runWithoutSaving}, which
     * has no output directory): clean the database first (a crashed earlier run cannot clean up after itself), run
     * the pipeline, then on success export the knowledge graph and wipe, or on failure wipe (best-effort) and
     * rethrow so the run aborts with no partial results, matching the {@link DataRepository}-only failsafe. The
     * export destination is {@link #runAndSave}'s output directory if this call came from there, otherwise
     * {@link #resolveConfiguredExportDirectory}, which always resolves to a usable directory (falling back to a
     * default one) so a run never silently loses its one deliverable.
     * <p>
     * Every wipe deletes all data in the database, so a knowledge-graph run needs a database of its own. Before the start-of-run wipe the run
     * checks what the database holds: an empty database is cleaned as before; data with a {@code RunMetadata} node, which every knowledge-graph
     * run writes first, was left behind by an earlier ArDoCo run and is deleted with a warning; other data is deleted with a warning only if
     * {@code PersistenceBridge::knowledgeGraphAllowWipe} or the environment variable {@code ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE} is {@code true},
     * otherwise the run fails before any write and leaves the database untouched.
     * <p>
     * The persistence settings are global per JVM. If another runner was set up after this one with a different storage mode, connection or, in
     * knowledge-graph mode, configuration, the run fails before any write instead of running with the other runner's settings.
     *
     * @throws IllegalStateException if the persistence settings changed since this instance's runner was set up, or, in knowledge-graph mode, if the
     *                               database holds data that no ArDoCo run wrote and the wipe is not allowed
     */
    @Override
    public void run() {
        PersistenceBridge.Settings currentSettings = PersistenceBridge.currentSettings();
        if (this.settingsAtSetUp != null && !this.settingsAtSetUp.equals(currentSettings)) {
            throw new IllegalStateException("The persistence settings changed after this runner was set up: it was set up with storage " + this.settingsAtSetUp
                    .storage() + ", the current storage is " + currentSettings
                            .storage() + " (or the knowledge-graph connection or configuration differs). Another runner was set up " + "in between; set up and run one runner at a time.");
        }
        boolean knowledgeGraphMode = PersistenceBridge.isKnowledgeGraphStorage();
        if (currentSettings instanceof PersistenceBridge.Settings.KnowledgeGraph knowledgeGraphSettings) {
            PersistenceHandler persistenceHandler = PersistenceBridge.requireHandler();
            checkDatabaseBeforeWipe(persistenceHandler.inspectDatabase(), knowledgeGraphSettings);
            classLogger.info("Knowledge-graph mode: cleaning the database before the run (a crashed earlier run may have left data behind)");
            persistenceHandler.deleteAllData();
        }

        boolean completed = false;
        try {
            if (knowledgeGraphMode) {
                writeRunMetadataStart();
                writeProjectMetadata();
            }
            super.run();
            completed = true;
        } finally {
            if (knowledgeGraphMode && !completed) {
                wipeAfterFailure();
            }
        }

        if (knowledgeGraphMode) {
            exportAndWipeKnowledgeGraph();
        }
    }

    /**
     * Decides whether the start-of-run wipe may delete what the database holds: an empty database or data of an earlier ArDoCo run (a
     * {@code RunMetadata} node) may be deleted, other data only with the opt-in. Logs one warning before a non-empty database is deleted. The
     * messages name the database by {@link PersistenceBridge.Settings.KnowledgeGraph#location()}, which never contains a password and, for a
     * handler registered from outside, says so instead of showing a uri.
     *
     * @throws IllegalStateException if the database holds data without a {@code RunMetadata} node and the wipe is not allowed
     */
    private static void checkDatabaseBeforeWipe(PersistenceHandler.DatabaseContents contents, PersistenceBridge.Settings.KnowledgeGraph settings) {
        if (contents.nodeCount() == 0) {
            return;
        }
        if (contents.hasRunMetadata()) {
            classLogger.warn(
                    "Knowledge-graph mode: the database at {} is not empty (node count {}) and has a RunMetadata node, so an earlier ArDoCo run left the data behind; deleting all data before the run",
                    settings.location(), contents.nodeCount());
        } else if (settings.allowWipe()) {
            classLogger.warn(
                    "Knowledge-graph mode: the database at {} is not empty (node count {}) and has no RunMetadata node, so no ArDoCo run wrote the data; deleting all data before the run because PersistenceBridge::knowledgeGraphAllowWipe or ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE is true",
                    settings.location(), contents.nodeCount());
        } else {
            throw new IllegalStateException("Knowledge-graph mode: the run stopped before any write. The database at " + settings
                    .location() + " is not empty (node count " + contents
                            .nodeCount() + ") and has no RunMetadata node, so no ArDoCo run wrote the data. A knowledge-graph run deletes all data in its database at the start and end of every run. Use a dedicated database server or container for ArDoCo, or allow the deletion with the configuration key PersistenceBridge::knowledgeGraphAllowWipe=true or the environment variable ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE=true.");
        }
    }

    private void writeRunMetadataStart() {
        List<String> droppedKeys = new ArrayList<>();
        var filteredConfiguration = RunMetadataFilter.filterSecrets(PersistenceBridge.getInstance().getLastAppliedConfiguration(), droppedKeys);
        if (!droppedKeys.isEmpty()) {
            classLogger.info("Run metadata: dropped {} secret-like configuration key(s): {}", droppedKeys.size(), droppedKeys);
        }
        String configurationJson;
        try {
            configurationJson = JsonHandling.createObjectMapper().writeValueAsString(filteredConfiguration);
        } catch (JacksonException e) {
            throw new IllegalStateException("Failed to serialize the run configuration for run metadata", e);
        }
        PersistenceBridge.requireHandler().saveRunMetadataStart(this.projectName, Instant.now().toString(), configurationJson);
    }

    private void writeProjectMetadata() {
        this.getDataRepository()
                .getData(InputTextData.ID, InputTextData.class)
                .ifPresent(inputText -> PersistenceBridge.requireHandler().saveProjectMetadata(this.projectName, inputText.getText()));
    }

    /**
     * Runs the ARDoCo pipeline and saves the results to the specified output directory. The knowledge-graph-mode lifecycle
     * (clean/export/wipe) runs inside {@link #run()}; this method only has to tell it where to export.
     *
     * @param outputDir the directory where output files should be saved
     * @return the ARDoCo result containing all analysis data, or null if the pipeline is not properly initialized
     */
    public @Nullable ArdocoResult runAndSave(File outputDir) {
        classLogger.info("Starting {}", this.projectName);

        if (!this.hasPipelineSteps()) {
            this.getLogger().error("Pipeline has not been defined and initialized beforehand. Aborting!");
            return null;
        }

        this.pendingKnowledgeGraphExportDirectory = outputDir;
        var startTime = Instant.now();
        this.run();
        var endTime = Instant.now();

        ArdocoResult arDoCoResult = new ArdocoResult(this.getDataRepository());
        saveOutput(this.projectName, outputDir, arDoCoResult);

        if (this.getLogger().isInfoEnabled()) {
            var duration = Duration.between(startTime, endTime);
            long minutesPart = duration.toMinutes();
            int secondsPart = duration.toSecondsPart();
            int millisPart = duration.toMillisPart();
            String durationString = String.format("%02d:%02d.%03d", minutesPart, secondsPart, millisPart);
            classLogger.info(durationString);
        }
        return arDoCoResult;
    }

    /**
     * Writes the run's knowledge graph as a lossless JSON dump, then wipes the database: in knowledge-graph mode, the database is a
     * transient per-run store like the {@link DataRepository}, so nothing but the exported graph survives. The
     * export directory is {@link #runAndSave}'s output directory if set, otherwise
     * {@link #resolveConfiguredExportDirectory} - which always returns a usable directory, falling back to a default
     * one, so the wipe below never discards the graph silently. Both steps are unguarded: a
     * failure here means the run's one deliverable - the knowledge graph - was not safely captured, so the run must
     * abort rather than silently lose it.
     */
    private void exportAndWipeKnowledgeGraph() {
        File exportDirectory = this.pendingKnowledgeGraphExportDirectory != null ?
                this.pendingKnowledgeGraphExportDirectory :
                resolveConfiguredExportDirectory();
        this.pendingKnowledgeGraphExportDirectory = null;

        PersistenceHandler persistenceHandler = PersistenceBridge.requireHandler();
        persistenceHandler.saveRunMetadataFinish(this.projectName, Instant.now().toString());

        classLogger.debug("Exporting the knowledge graph...");
        String json = persistenceHandler.exportGraphAsJson();
        File file = getOutputFile(this.projectName, exportDirectory, "knowledgeGraph_", ".json");
        try {
            Files.createDirectories(exportDirectory.toPath());
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write the knowledge graph export to " + file, e);
        }
        classLogger.info("Wrote the knowledge graph to {}", file);

        classLogger.info("Wiping the knowledge-graph database (transient per-run store; the export above is what is kept)...");
        persistenceHandler.deleteAllData();
    }

    /**
     * Resolves the export directory for a bare {@code run()} that did not go through {@link #runAndSave} (e.g.
     * {@code ArdocoRunner#runWithoutSaving}, which has no output directory): the {@value #CONFIGURED_EXPORT_PATH_KEY}
     * configuration key, then the {@value #CONFIGURED_EXPORT_PATH_ENV_VAR} environment variable, else
     * {@value #DEFAULT_EXPORT_DIRECTORY} in the current working directory. Always returns a directory - the wipe in
     * {@link #exportAndWipeKnowledgeGraph} must never discard the graph silently for lack of a destination.
     */
    private static File resolveConfiguredExportDirectory() {
        String configured = PersistenceBridge.getInstance().getLastAppliedConfiguration().get(CONFIGURED_EXPORT_PATH_KEY);
        if (configured == null) {
            configured = Environment.getEnv(CONFIGURED_EXPORT_PATH_ENV_VAR);
        }
        if (configured != null) {
            return new File(configured);
        }
        File defaultDirectory = new File(DEFAULT_EXPORT_DIRECTORY);
        classLogger.info("Knowledge-graph mode: no output directory and no configured export path ({}); exporting to the default directory {}",
                CONFIGURED_EXPORT_PATH_KEY, defaultDirectory.getAbsolutePath());
        return defaultDirectory;
    }

    /**
     * Best-effort wipe after a failed run, called while the run's failure propagates to the caller: that failure
     * must abort the run either way, so a failure to wipe here is logged, not thrown (it would otherwise mask the
     * original failure). The failure itself is not logged here; the caller receives it. A database left behind after
     * an aborted run is cleaned up by the next run's own start-of-run wipe.
     */
    private void wipeAfterFailure() {
        classLogger.error("Run failed; wiping the knowledge-graph database so no partial results are kept");
        try {
            PersistenceBridge.requireHandler().deleteAllData();
        } catch (RuntimeException wipeException) {
            classLogger.warn("Failed to wipe the knowledge-graph database after the aborted run; a stale database may remain until the next run starts",
                    wipeException);
        }
    }

    private static void saveOutput(String name, File outputDir, ArdocoResult arDoCoResult) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(outputDir);
        Objects.requireNonNull(arDoCoResult);

        classLogger.info("Starting to write output...");
        FilePrinter.writeTraceabilityLinkRecoveryOutput(getOutputFile(name, outputDir, "traceLinks_", ".txt"), arDoCoResult);
        FilePrinter.writeTraceLinksAsCsv(arDoCoResult, outputDir);
        FilePrinter.writeInconsistencyOutput(getOutputFile(name, outputDir, "inconsistencyDetection_", ".txt"), arDoCoResult);
        classLogger.info("Finished to write output.");
    }

    private static File getOutputFile(String name, File outputDir, String prefix, String extension) {
        var filename = prefix + name + extension;
        var filepath = outputDir.toPath().resolve(filename);
        return filepath.toFile();
    }

}
