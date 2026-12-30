/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

/**
 * Storage mode for {@link PersistenceBridge}.
 *
 * @see PersistenceBridge
 */
public enum PersistenceStorage {
    /** No knowledge-graph writes; the {@link edu.kit.kastel.mcse.ardoco.core.data.DataRepository DataRepository} is the only store. Default. */
    MEMORY("memory"),
    /**
     * The knowledge graph is built up in its database during the run alongside the DataRepository (text, models, NounMappings,
     * RecommendedInstances, NER, trace links, inconsistencies).
     */
    KNOWLEDGE_GRAPH("knowledgegraph");

    private final String key;

    PersistenceStorage(String key) {
        this.key = key;
    }

    /**
     * {@return the lower-case configuration value, e.g. {@code "memory"} or {@code "knowledgegraph"}} Matched exactly (case-sensitively) by
     * {@link PersistenceBridge}, consistent with every other configuration value in ArDoCo.
     */
    @Override
    public String toString() {
        return this.key;
    }
}
