/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Supplier;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.configuration.AbstractConfigurable;
import edu.kit.kastel.mcse.ardoco.core.configuration.Configurable;

/**
 * Holder for a concrete {@link PersistenceHandler} (the knowledge-graph backend, today the Neo4j module) so pipeline stages can access persistence
 * statically.
 *
 * <p>{@link #storage} is the only persistence switch, evaluated once per {@link #applyConfiguration}:
 * <ul>
 * <li>{@code storage = memory} (the default, also when the key is absent): nothing is written to the knowledge graph; the
 * {@code DataRepository} is the only store.</li>
 * <li>{@code storage = knowledgegraph}: the {@code DataRepository} stays the working store and every persisted kind is written to
 * the knowledge graph alongside it. A {@link PersistenceHandler} is bootstrapped via {@link ServiceLoader} if none is registered yet;
 * if that is not possible, the configuration fails. Every persistence failure propagates, so the run aborts.</li>
 * </ul>
 * Any other storage value, including the former value {@code neo4j}, is rejected with an {@link IllegalArgumentException} that names the
 * valid values.
 * In knowledge-graph mode the Neo4j connection is read from the configuration keys {@value #KEY_NEO4J_URI}, {@value #KEY_NEO4J_USERNAME} and
 * {@value #KEY_NEO4J_PASSWORD}, else from the environment variables {@code NEO4J_URI}, {@code NEO4J_USERNAME} and {@code NEO4J_PASSWORD}
 * (also read from a {@code .env} file). A blank value counts as not set. The uri and the username have defaults, the password is optional and
 * has no default: without a password the connection uses no authentication, for a Neo4j started with {@code NEO4J_AUTH=none}.
 * {@value #KEY_ALLOW_WIPE} or {@code ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE} ({@code true}, default {@code false}) allows a run to delete a
 * non-empty database that no ArDoCo run wrote; see {@link Settings.KnowledgeGraph#allowWipe()}.
 * The configuration keys of the removed per-kind write flags ({@link #LEGACY_KEYS}) are rejected with an
 * {@link IllegalArgumentException} naming the storage key, and renamed keys ({@link #RENAMED_KEYS}) with one naming the new key.
 */
public class PersistenceBridge extends AbstractConfigurable {
    private static final Logger LOGGER = LoggerFactory.getLogger(PersistenceBridge.class);

    private static final PersistenceBridge INSTANCE = new PersistenceBridge();

    /** Default Bolt URI. {@code 127.0.0.1}, not {@code localhost}: avoids IPv6 resolution trouble seen on Windows. */
    private static final String DEFAULT_NEO4J_URI = "bolt://127.0.0.1:7687";
    private static final String DEFAULT_NEO4J_USERNAME = "neo4j";

    private static final String KEY_STORAGE = "PersistenceBridge::storage";
    private static final String KEY_NEO4J_URI = "PersistenceBridge::neo4jUri";
    private static final String KEY_NEO4J_USERNAME = "PersistenceBridge::neo4jUsername";
    private static final String KEY_NEO4J_PASSWORD = "PersistenceBridge::neo4jPassword";
    private static final String KEY_ALLOW_WIPE = "PersistenceBridge::knowledgeGraphAllowWipe";
    private static final String ENV_NEO4J_PASSWORD = "NEO4J_PASSWORD";
    private static final String ENV_ALLOW_WIPE = "ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE";

    /** Stands in for the password digest in the connection key when no password is set. */
    private static final String NO_PASSWORD = "-";

    static final List<String> LEGACY_KEYS = List.of("PersistenceBridge::usePersistence", "PersistenceBridge::persistTextState",
            "PersistenceBridge::persistRecommendations", "PersistenceBridge::persistNerConnection");

    /** Former configuration keys and the keys that replace them; a former key is rejected with a message naming its replacement. */
    static final ImmutableSortedMap<String, String> RENAMED_KEYS = SortedMaps.immutable.with("PersistenceBridge::neo4jAllowWipe", KEY_ALLOW_WIPE);

    /** The valid storage values, for messages. */
    private static final String STORAGE_VALUES = PersistenceStorage.MEMORY + "|" + PersistenceStorage.KNOWLEDGE_GRAPH;

    /**
     * Max items per batched Cypher round trip (see {@link DeferredWrites#chunk(List)}); one commit per chunk is fine, a later failure wipes everything
     * anyway.
     */
    private static final int WRITE_CHUNK_SIZE = 2000;

    /** Stage name logged for a write-behind scope opened without one, see {@link #withDeferredWrites(Supplier)}. */
    private static final String UNNAMED_STAGE = "<unnamed>";

    /** Write scope of the current thread, see {@link #withDeferredWrites(Supplier)}. */
    private static final ThreadLocal<DeferredWrites> DEFERRED_WRITES = new ThreadLocal<>();

    /**
     * Storage mode for this run, see the class javadoc. Kept as the raw configuration value and mapped to a {@link PersistenceStorage} in
     * {@link #delegateApplyConfigurationToInternalObjects}, so an unknown value is rejected with a message that names the valid values.
     */
    @Configurable
    private String storage = PersistenceStorage.MEMORY.toString();

    /** Settings in effect, replaced only after a configuration has been applied completely (a failed bootstrap leaves {@link Settings.Memory}). */
    private Settings applied = new Settings.Memory();

    /** The registered handler and where it came from. */
    private Registration registration = new None();

    /**
     * Storage mode, connection and configuration in effect: {@link Memory} in memory mode, {@link KnowledgeGraph} in knowledge-graph mode. Two
     * settings are equal if they have the same storage mode and, in knowledge-graph mode, the same connection and an equal configuration, so a
     * runner can detect that another runner
     * changed them. {@link #toString()} shows only the storage mode, so a value can be compared but never leaks connection details or configuration
     * values into a message.
     */
    public sealed interface Settings {

        /**
         * @return the storage mode of these settings
         */
        PersistenceStorage storage();

        /**
         * Memory mode: nothing is written to the knowledge graph.
         */
        record Memory() implements Settings {
            @Override
            public PersistenceStorage storage() {
                return PersistenceStorage.MEMORY;
            }

            @Override
            public String toString() {
                return String.valueOf(storage());
            }
        }

        /**
         * Knowledge-graph mode. The connection is a key of uri, username and a SHA-256 digest of the password. The configuration is the whole
         * configuration map a knowledge-graph run reads from {@link #getLastAppliedConfiguration()} (for its run metadata and its configured export
         * path), so two runners with the same connection but another configuration have different settings.
         *
         * @param connection    the connection key
         * @param uri           the Neo4j uri of the connection, for messages
         * @param allowWipe     whether a run may delete a non-empty database that has no {@code RunMetadata} node, i.e. data that no ArDoCo run
         *                      wrote ({@code PersistenceBridge::knowledgeGraphAllowWipe} or {@code ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE} set to
         *                      {@code true})
         * @param configuration the applied configuration
         */
        record KnowledgeGraph(String connection, String uri, boolean allowWipe, ImmutableSortedMap<String, String> configuration) implements Settings {
            @Override
            public PersistenceStorage storage() {
                return PersistenceStorage.KNOWLEDGE_GRAPH;
            }

            @Override
            public String toString() {
                return String.valueOf(storage());
            }
        }
    }

    /**
     * The registered handler: {@link None}, {@link External} (set by a test or the Spring activator) or {@link Bootstrapped} (created here via
     * {@link ServiceLoader} for a connection key).
     */
    private sealed interface Registration permits None, External, Bootstrapped {
    }

    private record None() implements Registration {
    }

    private record External(PersistenceHandler handler) implements Registration {
    }

    private record Bootstrapped(PersistenceHandler handler, String connection) implements Registration {
    }

    private PersistenceBridge() {
        // Private constructor for Singleton
    }

    public static PersistenceBridge getInstance() {
        return INSTANCE;
    }

    /**
     * Registers a handler set from outside (a test or the Spring activator). It is used in knowledge-graph mode and is never replaced by a
     * bootstrapped one.
     *
     * @param newHandler the handler to register
     */
    public static void setHandler(PersistenceHandler newHandler) {
        INSTANCE.registration = new External(Objects.requireNonNull(newHandler, "handler"));
    }

    /**
     * Removes the registered handler, so the next knowledge-graph configuration bootstraps one via {@link ServiceLoader}.
     */
    public static void clearHandler() {
        INSTANCE.registration = new None();
    }

    /**
     * Removes the registered handler if it is the given one.
     *
     * @param registered the handler to remove
     */
    public static void clearHandlerIfRegistered(PersistenceHandler registered) {
        boolean isRegistered = switch (INSTANCE.registration) {
            case None none -> false;
            case External external -> external.handler() == registered;
            case Bootstrapped bootstrapped -> bootstrapped.handler() == registered;
        };
        if (isRegistered) {
            clearHandler();
        }
    }

    public static PersistenceStorage getStorage() {
        return INSTANCE.applied.storage();
    }

    public static boolean isKnowledgeGraphStorage() {
        return INSTANCE.applied instanceof Settings.KnowledgeGraph;
    }

    /**
     * @return the storage mode, connection and, in knowledge-graph mode, the configuration of the last completely applied configuration
     */
    public static Settings currentSettings() {
        return INSTANCE.applied;
    }

    /**
     * Returns the registered handler for a caller that needs knowledge-graph storage, such as a write in knowledge-graph mode or a knowledge-graph
     * run that is already in progress.
     *
     * @return the registered handler
     * @throws IllegalStateException if the storage mode is not knowledgegraph (for example because another configuration was applied during the
     *                               run) or no handler is registered
     */
    public static PersistenceHandler requireHandler() {
        if (!isKnowledgeGraphStorage()) {
            throw new IllegalStateException(
                    KEY_STORAGE + " is " + getStorage() + ", not " + PersistenceStorage.KNOWLEDGE_GRAPH + ", so no PersistenceHandler is available; " + "the persistence settings were changed while a knowledge-graph run was in progress");
        }
        return switch (INSTANCE.registration) {
            case None none -> throw new IllegalStateException(
                    KEY_STORAGE + "=" + PersistenceStorage.KNOWLEDGE_GRAPH + " but no PersistenceHandler is registered");
            case External external -> external.handler();
            case Bootstrapped bootstrapped -> bootstrapped.handler();
        };
    }

    /**
     * Saves a noun mapping in knowledge-graph storage mode. Inside {@link #withDeferredWrites} the save is deferred and batched with the other
     * noun-mapping saves of the scope; a pending deletion of the same {@code ardocoId} is cancelled (the node is updated instead of deleted and
     * recreated).
     *
     * @param nounMapping the noun mapping to save
     */
    public static void saveNounMapping(NounMapping nounMapping) {
        if (!isKnowledgeGraphStorage()) {
            return;
        }
        DeferredWrites scope = DEFERRED_WRITES.get();
        if (scope != null) {
            scope.deferNounMappingSave(nounMapping);
            return;
        }
        requireHandler().saveNounMapping(nounMapping);
    }

    /**
     * Saves a collection of trace links in knowledge-graph storage mode. Inside {@link #withDeferredWrites} the save is deferred and batched with the
     * other trace-link saves of the scope.
     *
     * @param traceLinks the trace links to save
     */
    public static void saveTraceLinks(Collection<? extends TraceLink<?, ?>> traceLinks) {
        if (traceLinks.isEmpty() || !isKnowledgeGraphStorage()) {
            return;
        }
        DeferredWrites scope = DEFERRED_WRITES.get();
        if (scope != null) {
            scope.deferTraceLinks(traceLinks);
            return;
        }
        requireHandler().saveTraceLinks(traceLinks);
    }

    /**
     * Saves a collection of inconsistencies in knowledge-graph storage mode. Inside {@link #withDeferredWrites} the save is deferred and batched with
     * the other inconsistency saves of the scope.
     *
     * @param inconsistencies the inconsistencies to save
     */
    public static void addInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
        if (inconsistencies.isEmpty() || !isKnowledgeGraphStorage()) {
            return;
        }
        DeferredWrites scope = DEFERRED_WRITES.get();
        if (scope != null) {
            scope.deferInconsistencies(inconsistencies);
            return;
        }
        requireHandler().addInconsistencies(inconsistencies);
    }

    /**
     * Saves a named architecture entity in knowledge-graph storage mode. Inside {@link #withDeferredWrites} the save is deferred and batched (per
     * ArTEMiS target and linked/unlinked bucket) with the other NER saves of the scope.
     *
     * @param entity   the entity to save
     * @param target   the ArTEMiS target (metamodel and entity type) this entity belongs to
     * @param unlinked true if stored in the unlinked set
     */
    public static void saveNamedArchitectureEntity(NamedArchitectureEntity entity, ArtemisTarget target, boolean unlinked) {
        if (!isKnowledgeGraphStorage()) {
            return;
        }
        DeferredWrites scope = DEFERRED_WRITES.get();
        if (scope != null) {
            scope.deferNamedArchitectureEntity(entity, target, unlinked);
            return;
        }
        requireHandler().saveNamedArchitectureEntity(entity, target, unlinked);
    }

    /**
     * Returns the key under which a named architecture entity is stored: the target id, a colon and the entity name. The entity has no id of
     * its own; names are unique per target within one NER pass.
     *
     * @param target the ArTEMiS target the entity belongs to
     * @param entity the entity
     * @return the storage key
     */
    public static String namedArchitectureEntityKey(ArtemisTarget target, NamedArchitectureEntity entity) {
        return target.getId() + ":" + entity.getName();
    }

    /**
     * Deletes a noun mapping in knowledge-graph storage mode. Inside {@link #withDeferredWrites} the deletion is deferred to the end of the scope; it is
     * cancelled if a noun mapping with the same {@code ardocoId} is saved afterwards within the scope.
     *
     * @param ardocoId the ardocoId of the noun mapping to delete
     */
    public static void deleteNounMapping(String ardocoId) {
        if (!isKnowledgeGraphStorage()) {
            return;
        }
        DeferredWrites scope = DEFERRED_WRITES.get();
        if (scope != null) {
            scope.deferNounMappingDeletion(ardocoId);
            return;
        }
        requireHandler().deleteNounMapping(ardocoId);
    }

    /**
     * Saves a recommended instance in knowledge-graph storage mode if the metamodel is known. Inside {@link #withDeferredWrites} the save is deferred and
     * batched (per metamodel) with the other recommended-instance saves of the scope; multiple saves of the same instance within a scope result
     * in a single save of its final state.
     *
     * @param recommendedInstance the recommended instance to save
     * @param metamodel           the metamodel of the recommendation state the instance belongs to
     */
    public static void saveRecommendedInstance(RecommendedInstance recommendedInstance, Metamodel metamodel) {
        if (metamodel == null || !isKnowledgeGraphStorage()) {
            return;
        }
        DeferredWrites scope = DEFERRED_WRITES.get();
        if (scope != null) {
            scope.deferRecommendedInstanceSave(recommendedInstance, metamodel);
            return;
        }
        requireHandler().saveRecommendedInstance(recommendedInstance, metamodel);
    }

    /**
     * Runs {@code body} as one write-behind scope with no stage name (used for noun-mapping merges, see {@link #withDeferredWrites(String, Supplier)}).
     *
     * @param body the code to run
     * @param <T>  the result type
     * @return the result of {@code body}
     */
    public static <T> T withDeferredWrites(Supplier<T> body) {
        return withDeferredWrites(UNNAMED_STAGE, body);
    }

    /**
     * Runs {@code body} as one write-behind scope: knowledge-graph writes made during {@code body} (noun mappings, recommended instances, NER entities, trace
     * links, inconsistencies, and noun-mapping deletions) are collected instead of written immediately. When the outermost scope ends successfully,
     * the collected writes are flushed in a fixed order - noun mappings, recommended instances, NER entities, trace links, inconsistencies, then
     * deletions last - because trace links and inconsistencies match their endpoints (noun mappings, recommended instances, NER entities) by id, so
     * those endpoints must already exist in the database. A deletion is cancelled if the same {@code ardocoId} is saved again later in the scope.
     * Nested calls (e.g. a per-stage scope wrapping several per-merge scopes) join the outer scope and do not flush on their own.
     * <p>
     * On failure (an exception from {@code body}), the collected writes are discarded, not flushed: the caller's failure already aborts the whole
     * run, which wipes the database regardless (see the run lifecycle), so flushing a partial, possibly inconsistent batch first would be wasted
     * work and risk. If a flush itself fails, its exception propagates and the remaining writes of the scope are not flushed.
     *
     * @param stageName the name to log the flush under (e.g. the pipeline step id)
     * @param body      the code to run
     * @param <T>       the result type
     * @return the result of {@code body}
     */
    public static <T> T withDeferredWrites(String stageName, Supplier<T> body) {
        if (DEFERRED_WRITES.get() != null) {
            return body.get();
        }
        DeferredWrites scope = new DeferredWrites(stageName);
        DEFERRED_WRITES.set(scope);
        T result;
        try {
            result = body.get();
        } finally {
            DEFERRED_WRITES.remove();
        }
        scope.flush();
        return result;
    }

    /**
     * Writes collected by {@link #withDeferredWrites}. Thread-confined via {@link #DEFERRED_WRITES}.
     */
    @Deterministic
    private static final class DeferredWrites {
        private final String stageName;
        private final Map<String, NounMapping> pendingNounMappingSaves = new LinkedHashMap<>();
        private final Map<String, RecommendedInstanceSave> pendingRecommendedInstanceSaves = new LinkedHashMap<>();
        private final Map<String, NamedArchitectureEntitySave> pendingNamedArchitectureEntitySaves = new LinkedHashMap<>();
        private final List<TraceLink<?, ?>> pendingTraceLinks = new ArrayList<>();
        private final List<Inconsistency> pendingInconsistencies = new ArrayList<>();
        private final Set<String> pendingNounMappingDeletions = new LinkedHashSet<>();

        DeferredWrites(String stageName) {
            this.stageName = stageName;
        }

        /**
         * Splits {@code items} into chunks of at most {@link #WRITE_CHUNK_SIZE} rows, for batched Cypher round trips.
         */
        private static <T> List<List<T>> chunk(List<T> items) {
            List<List<T>> chunks = new ArrayList<>();
            for (int i = 0; i < items.size(); i += WRITE_CHUNK_SIZE) {
                chunks.add(items.subList(i, Math.min(i + WRITE_CHUNK_SIZE, items.size())));
            }
            return chunks;
        }

        void deferNounMappingSave(NounMapping nounMapping) {
            this.pendingNounMappingSaves.put(nounMapping.getArdocoId(), nounMapping);
            // The node is (re)written under this id in the same scope: keep it, cancel a pending deletion of it.
            this.pendingNounMappingDeletions.remove(nounMapping.getArdocoId());
        }

        void deferRecommendedInstanceSave(RecommendedInstance recommendedInstance, Metamodel metamodel) {
            String key = recommendedInstance.getId() + "|" + metamodel.name();
            this.pendingRecommendedInstanceSaves.put(key, new RecommendedInstanceSave(recommendedInstance, metamodel));
        }

        void deferNamedArchitectureEntity(NamedArchitectureEntity entity, ArtemisTarget target, boolean unlinked) {
            String key = namedArchitectureEntityKey(target, entity) + "|" + unlinked;
            this.pendingNamedArchitectureEntitySaves.put(key, new NamedArchitectureEntitySave(entity, target, unlinked));
        }

        void deferTraceLinks(Collection<? extends TraceLink<?, ?>> traceLinks) {
            this.pendingTraceLinks.addAll(traceLinks);
        }

        void deferInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
            this.pendingInconsistencies.addAll(inconsistencies);
        }

        void deferNounMappingDeletion(String ardocoId) {
            this.pendingNounMappingDeletions.add(ardocoId);
        }

        void flush() {
            flushNounMappingSaves();
            flushRecommendedInstanceSaves();
            flushNamedArchitectureEntitySaves();
            flushTraceLinks();
            flushInconsistencies();
            for (List<String> batch : chunk(new ArrayList<>(this.pendingNounMappingDeletions))) {
                requireHandler().deleteNounMappings(batch);
            }
            logFlush();
        }

        private void flushNounMappingSaves() {
            for (List<NounMapping> batch : chunk(new ArrayList<>(this.pendingNounMappingSaves.values()))) {
                requireHandler().saveNounMappings(batch);
            }
        }

        private void flushRecommendedInstanceSaves() {
            Map<Metamodel, List<RecommendedInstance>> byMetamodel = new LinkedHashMap<>();
            for (RecommendedInstanceSave save : this.pendingRecommendedInstanceSaves.values()) {
                byMetamodel.computeIfAbsent(save.metamodel(), ignored -> new ArrayList<>()).add(save.recommendedInstance());
            }
            for (Map.Entry<Metamodel, List<RecommendedInstance>> entry : byMetamodel.entrySet()) {
                for (List<RecommendedInstance> batch : chunk(entry.getValue())) {
                    requireHandler().saveRecommendedInstances(batch, entry.getKey());
                }
            }
        }

        private void flushNamedArchitectureEntitySaves() {
            Map<NamedArchitectureEntityBucket, List<NamedArchitectureEntity>> byTargetAndLinkage = new LinkedHashMap<>();
            for (NamedArchitectureEntitySave save : this.pendingNamedArchitectureEntitySaves.values()) {
                NamedArchitectureEntityBucket bucket = new NamedArchitectureEntityBucket(save.target(), save.unlinked());
                byTargetAndLinkage.computeIfAbsent(bucket, ignored -> new ArrayList<>()).add(save.entity());
            }
            for (Map.Entry<NamedArchitectureEntityBucket, List<NamedArchitectureEntity>> entry : byTargetAndLinkage.entrySet()) {
                NamedArchitectureEntityBucket bucket = entry.getKey();
                for (List<NamedArchitectureEntity> batch : chunk(entry.getValue())) {
                    requireHandler().saveNamedArchitectureEntities(batch, bucket.target(), bucket.unlinked());
                }
            }
        }

        private void flushTraceLinks() {
            if (!this.pendingTraceLinks.isEmpty()) {
                requireHandler().saveTraceLinks(this.pendingTraceLinks);
            }
        }

        private void flushInconsistencies() {
            for (List<Inconsistency> batch : chunk(this.pendingInconsistencies)) {
                requireHandler().addInconsistencies(batch);
            }
        }

        private void logFlush() {
            if (this.pendingNounMappingSaves.isEmpty() && this.pendingRecommendedInstanceSaves.isEmpty() && this.pendingNamedArchitectureEntitySaves
                    .isEmpty() && this.pendingTraceLinks.isEmpty() && this.pendingInconsistencies.isEmpty() && this.pendingNounMappingDeletions.isEmpty()) {
                return;
            }
            StringBuilder counts = new StringBuilder();
            appendCount(counts, "NounMappings", this.pendingNounMappingSaves.size());
            appendCount(counts, "RecommendedInstances", this.pendingRecommendedInstanceSaves.size());
            appendCount(counts, "NamedArchitectureEntities", this.pendingNamedArchitectureEntitySaves.size());
            appendCount(counts, "TraceLinks", this.pendingTraceLinks.size());
            appendCount(counts, "Inconsistencies", this.pendingInconsistencies.size());
            appendCount(counts, "NounMapping deletions", this.pendingNounMappingDeletions.size());
            LOGGER.info("Flushed persistence for stage {}: {}", this.stageName, counts);
        }

        private static void appendCount(StringBuilder builder, String label, int count) {
            if (count == 0) {
                return;
            }
            if (!builder.isEmpty()) {
                builder.append(", ");
            }
            builder.append(count).append(' ').append(label);
        }
    }

    private record RecommendedInstanceSave(RecommendedInstance recommendedInstance, Metamodel metamodel) {
    }

    private record NamedArchitectureEntitySave(NamedArchitectureEntity entity, ArtemisTarget target, boolean unlinked) {
    }

    private record NamedArchitectureEntityBucket(ArtemisTarget target, boolean unlinked) {
    }

    @Override
    protected void delegateApplyConfigurationToInternalObjects(ImmutableSortedMap<String, String> additionalConfiguration) {
        this.applied = new Settings.Memory();
        for (String legacyKey : LEGACY_KEYS) {
            if (additionalConfiguration.containsKey(legacyKey)) {
                throw new IllegalArgumentException(legacyKey + " is no longer supported; use " + KEY_STORAGE + "=" + STORAGE_VALUES + " instead");
            }
        }
        for (String renamedKey : RENAMED_KEYS.keysView()) {
            if (additionalConfiguration.containsKey(renamedKey)) {
                throw new IllegalArgumentException(renamedKey + " is no longer supported; use " + RENAMED_KEYS.get(renamedKey) + " instead");
            }
        }
        if (!additionalConfiguration.containsKey(KEY_STORAGE)) {
            this.storage = PersistenceStorage.MEMORY.toString();
        }
        if (parseStorage(this.storage) != PersistenceStorage.KNOWLEDGE_GRAPH) {
            return;
        }
        String uri = resolveConnectionProperty(additionalConfiguration, KEY_NEO4J_URI, "NEO4J_URI", DEFAULT_NEO4J_URI);
        String username = resolveConnectionProperty(additionalConfiguration, KEY_NEO4J_USERNAME, "NEO4J_USERNAME", DEFAULT_NEO4J_USERNAME);
        String password = resolveConnectionProperty(additionalConfiguration, KEY_NEO4J_PASSWORD, ENV_NEO4J_PASSWORD);
        boolean allowWipe = Boolean.parseBoolean(resolveConnectionProperty(additionalConfiguration, KEY_ALLOW_WIPE, ENV_ALLOW_WIPE, "false").trim());
        String connection = connectionKey(uri, username, password);
        boolean needsBootstrap = switch (this.registration) {
            case None none -> true;
            case External external -> false;
            case Bootstrapped bootstrapped -> !bootstrapped.connection().equals(connection);
        };
        if (needsBootstrap) {
            this.registration = bootstrapHandler(uri, username, password, connection);
        }
        this.applied = new Settings.KnowledgeGraph(connection, uri, allowWipe, additionalConfiguration);
    }

    /**
     * Maps a configured storage value to its {@link PersistenceStorage}, matching {@link PersistenceStorage#toString()} exactly.
     *
     * @throws IllegalArgumentException if the value is none of the valid values; the message names the valid values
     */
    private static PersistenceStorage parseStorage(String value) {
        for (PersistenceStorage candidate : PersistenceStorage.values()) {
            if (candidate.toString().equals(value)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException(KEY_STORAGE + "=" + value + " is not supported; use " + KEY_STORAGE + "=" + STORAGE_VALUES);
    }

    private static String connectionKey(String uri, String username, @Nullable String password) {
        if (password == null) {
            return uri + "\n" + username + "\n" + NO_PASSWORD;
        }
        try {
            byte[] passwordDigest = MessageDigest.getInstance("SHA-256").digest(password.getBytes(StandardCharsets.UTF_8));
            return uri + "\n" + username + "\n" + HexFormat.of().formatHex(passwordDigest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /**
     * Resolves a connection property: the configuration map, then the environment variable (also read from a {@code .env} file), then the default.
     * A blank value counts as not set. The Neo4j connection settings are not {@link Configurable} fields: a configurable field takes its value from the
     * configuration map only, while
     * these also fall back to an environment variable. They are read directly from the raw map instead, and only in knowledge-graph mode, so a
     * memory-mode configuration reads no environment variable. The wipe opt-in is resolved the same way.
     */
    private static String resolveConnectionProperty(ImmutableSortedMap<String, String> additionalConfiguration, String key, String envVariable,
            String defaultValue) {
        String resolved = resolveConnectionProperty(additionalConfiguration, key, envVariable);
        return resolved != null ? resolved : defaultValue;
    }

    /**
     * Resolves a connection property without a default, like {@link #resolveConnectionProperty(ImmutableSortedMap, String, String, String)}.
     *
     * @return the value, or {@code null} if neither the configuration map nor the environment sets a non-blank one
     */
    private static @Nullable String resolveConnectionProperty(ImmutableSortedMap<String, String> additionalConfiguration, String key, String envVariable) {
        String configured = additionalConfiguration.get(key);
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        String fromEnvironment = Environment.getEnv(envVariable);
        return fromEnvironment == null || fromEnvironment.isBlank() ? null : fromEnvironment;
    }

    /**
     * Looks up a {@link PersistenceHandlerProvider} via {@link ServiceLoader} and returns the registration of the handler it creates, after the
     * provider's connectivity check. Called when no handler is registered yet, or when the handler was bootstrapped here for other connection
     * settings (a handler set by a test or the Spring activator wins). Without a password the provider connects without authentication. On any
     * failure no handler stays registered, so the next configuration bootstraps again.
     *
     * @return the registration of the created handler for the given connection key
     * @throws IllegalStateException if no provider is registered, or the provider could not connect
     */
    private static Registration bootstrapHandler(String uri, String username, @Nullable String password, String connection) {
        try {
            return new Bootstrapped(createHandler(uri, username, password), connection);
        } catch (RuntimeException ex) {
            clearHandler();
            throw ex;
        }
    }

    private static PersistenceHandler createHandler(String uri, String username, @Nullable String password) {
        PersistenceHandlerProvider provider = ServiceLoader.load(PersistenceHandlerProvider.class)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        KEY_STORAGE + "=" + PersistenceStorage.KNOWLEDGE_GRAPH + " but no PersistenceHandlerProvider is registered via ServiceLoader. Add a module " + "providing one (e.g. 'neo4j-schema') to the runtime classpath. Attempted connection: " + uri + " as " + username));

        var connectionProperties = SortedMaps.mutable.<String, String>empty();
        connectionProperties.put(PersistenceHandlerProvider.PROPERTY_URI, uri);
        connectionProperties.put(PersistenceHandlerProvider.PROPERTY_USERNAME, username);
        if (password != null) {
            connectionProperties.put(PersistenceHandlerProvider.PROPERTY_PASSWORD, password);
        }

        PersistenceHandler created;
        try {
            created = provider.createHandler(connectionProperties.toImmutable());
        } catch (RuntimeException ex) {
            throw new IllegalStateException(
                    KEY_STORAGE + "=" + PersistenceStorage.KNOWLEDGE_GRAPH + ": could not connect to Neo4j at " + uri + " as " + username + ": " + ex
                            .getMessage(), ex);
        }
        if (created == null) {
            throw new IllegalStateException("PersistenceHandlerProvider " + provider.getClass().getName() + " returned no handler for " + uri);
        }
        if (password == null) {
            LOGGER.info("Neo4j persistence bootstrapped via ServiceLoader provider {} (uri={}, without authentication)", provider.getClass().getName(), uri);
        } else {
            LOGGER.info("Neo4j persistence bootstrapped via ServiceLoader provider {} (uri={}, username={})", provider.getClass().getName(), uri, username);
        }
        return created;
    }
}
