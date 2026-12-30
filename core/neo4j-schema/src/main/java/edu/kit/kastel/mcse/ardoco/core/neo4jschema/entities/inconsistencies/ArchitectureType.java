/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.inconsistencies;

/**
 * The part of the input a traceable node belongs to: the architecture model, the code model or the documentation. Each traceable node returns its part from
 * {@code getModelType()}.
 */
public enum ArchitectureType {
    ARCHITECTURE, CODE, DOCUMENTATION;
}
