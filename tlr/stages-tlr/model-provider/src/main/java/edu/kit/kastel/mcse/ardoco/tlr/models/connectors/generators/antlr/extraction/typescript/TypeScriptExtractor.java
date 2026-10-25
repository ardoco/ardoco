/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.AntlrExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.TypeScriptModelMapper;

/**
 * Sets up the ElementExtractor and ModelMapper for the TypeScript language.
 */
public class TypeScriptExtractor extends AntlrExtractor {

    public TypeScriptExtractor(CodeItemRepository repository, String path) {
        super(repository, path, ProgrammingLanguage.TYPESCRIPT);
        TypeScriptElementStorageRegistry elementManager = new TypeScriptElementStorageRegistry();
        this.mapper = new TypeScriptModelMapper(repository, elementManager);
        this.elementExtractor = new TypeScriptElementExtractor(elementManager);
    }

}
