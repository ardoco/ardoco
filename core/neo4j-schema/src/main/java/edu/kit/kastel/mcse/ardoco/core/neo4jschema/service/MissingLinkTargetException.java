/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

public class MissingLinkTargetException extends UnresolvedPersistenceTargetException {

    public MissingLinkTargetException(String message) {
        super(message);
    }
}
