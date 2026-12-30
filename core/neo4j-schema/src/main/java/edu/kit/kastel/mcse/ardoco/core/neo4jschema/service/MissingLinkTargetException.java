/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

/**
 * Thrown when a save finds no node or more than one node for the end of a relationship it writes (for example a model item, a sentence, a noun mapping or
 * a recommended instance). The message names the relations and counts with the first examples.
 */
public class MissingLinkTargetException extends UnresolvedPersistenceTargetException {

    public MissingLinkTargetException(String message) {
        super(message);
    }
}
