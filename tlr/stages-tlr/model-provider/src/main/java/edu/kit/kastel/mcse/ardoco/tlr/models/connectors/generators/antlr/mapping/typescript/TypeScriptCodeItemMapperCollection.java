/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript;

import java.util.List;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.CodeItemMapperCollection;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers.ClassMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers.CompilationUnitMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers.FunctionMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers.InterfaceMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.mappers.PackageMapper;

/**
 * Responsible for defining the CodeItemMapperCollection to be used for mapping TypeScript elements.
 */
public class TypeScriptCodeItemMapperCollection extends CodeItemMapperCollection {

    public TypeScriptCodeItemMapperCollection(CodeItemRepository repository, TypeScriptElementStorageRegistry elementRegistry) {
        this.mappers = List.of(//
                new FunctionMapper(repository, this, elementRegistry),//
                new ClassMapper(repository, this, elementRegistry),//
                new InterfaceMapper(repository, this, elementRegistry),//
                new CompilationUnitMapper(repository, this, elementRegistry),//
                new PackageMapper(repository, this, elementRegistry)//
        );
    }

}
