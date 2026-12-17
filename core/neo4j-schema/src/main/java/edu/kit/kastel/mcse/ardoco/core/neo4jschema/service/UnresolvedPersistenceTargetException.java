/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

/**
 * Base class of the exceptions thrown when a write to the graph cannot resolve the node a relationship should point to. It fails the run, so no partial
 * graph is exported.
 */
public class UnresolvedPersistenceTargetException extends RuntimeException {

    public UnresolvedPersistenceTargetException(String message) {
        super(message);
    }
}
