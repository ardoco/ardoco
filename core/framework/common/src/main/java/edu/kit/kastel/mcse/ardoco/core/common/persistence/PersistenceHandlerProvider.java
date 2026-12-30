/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

/**
 * Bootstraps a concrete {@link PersistenceHandler} for {@link PersistenceBridge}, discovered via
 * {@link java.util.ServiceLoader} (a {@code META-INF/services} entry).
 *
 * <p>This indirection exists so that runner modules (e.g. {@code pipeline-tlr}, {@code pipeline-id}) never need a
 * compile-time dependency on {@code neo4j-schema}: that module already depends on them (it builds the pipeline
 * states it persists), so a direct dependency the other way would be a cycle. {@code neo4j-schema} instead ships
 * both the implementation and its {@code META-INF/services} registration; {@link PersistenceBridge} finds it purely
 * at runtime.
 *
 * <p>A provider owns the connection settings of its backend: it reads them from the run configuration (under keys of its own) and from the
 * environment. {@link PersistenceBridge} only passes the configuration on and compares {@link Connection#key()} to decide whether a handler it
 * bootstrapped earlier can be kept.
 *
 * @see PersistenceBridge
 */
public interface PersistenceHandlerProvider {

    /**
     * The resolved connection of a provider.
     *
     * @param key      identifies the connection; two configurations with the same key may share a handler. Contains a password only as a digest.
     * @param location where the handler connects, for messages; never contains a password
     */
    record Connection(String key, String location) {
    }

    /**
     * Resolves this provider's connection settings from the configuration and the environment, without connecting.
     *
     * @param configuration the run configuration
     * @return the resolved connection
     */
    Connection connection(ImmutableSortedMap<String, String> configuration);

    /**
     * Creates or reuses a {@link PersistenceHandler} connected with the settings that {@link #connection(ImmutableSortedMap)} resolves from the same
     * configuration.
     *
     * @param configuration the run configuration
     * @return a handler ready to use; never {@code null}
     * @throws RuntimeException if no connection could be established; the message names the location and never a password
     */
    PersistenceHandler createHandler(ImmutableSortedMap<String, String> configuration);
}
