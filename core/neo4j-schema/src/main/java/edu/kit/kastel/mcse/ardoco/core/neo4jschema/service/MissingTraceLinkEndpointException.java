/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

public class MissingTraceLinkEndpointException extends UnresolvedPersistenceTargetException {

    public MissingTraceLinkEndpointException(String message) {
        super(message);
    }
}
