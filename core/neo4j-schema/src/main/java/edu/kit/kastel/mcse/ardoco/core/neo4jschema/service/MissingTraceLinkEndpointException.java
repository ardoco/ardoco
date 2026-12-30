/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

/**
 * Thrown when saving trace links finds no node or more than one node for the source or the target of a trace link, or when the kinds of its endpoints do
 * not determine the type of the link.
 */
public class MissingTraceLinkEndpointException extends UnresolvedPersistenceTargetException {

    public MissingTraceLinkEndpointException(String message) {
        super(message);
    }
}
