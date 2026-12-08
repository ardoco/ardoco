/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.AntlrExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.typescript.TypeScriptModelMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.typescript.TreeSitterTypeScriptElementExtractor;

/**
 * Sets up the ElementExtractor and ModelMapper for the TypeScript language.
 * On this spike branch the default structure frontend is tree-sitter; the ANTLR
 * {@link TypeScriptElementExtractor} remains available for comparison.
 */
public class TypeScriptExtractor extends AntlrExtractor {

    public enum StructureBackend {
        ANTLR, TREE_SITTER
    }

    public TypeScriptExtractor(CodeItemRepository repository, String path) {
        this(repository, path, StructureBackend.TREE_SITTER);
    }

    public TypeScriptExtractor(CodeItemRepository repository, String path, StructureBackend backend) {
        this(repository, path, backend, new TypeScriptElementStorageRegistry());
    }

    private TypeScriptExtractor(CodeItemRepository repository, String path, StructureBackend backend, TypeScriptElementStorageRegistry elementManager) {
        super(repository, path, ProgrammingLanguage.TYPESCRIPT, new TypeScriptModelMapper(repository, elementManager), createElementExtractor(backend,
                elementManager));
    }

    private static ElementExtractor createElementExtractor(StructureBackend backend, TypeScriptElementStorageRegistry elementManager) {
        return switch (backend) {
            case ANTLR -> new TypeScriptElementExtractor(elementManager);
            case TREE_SITTER -> new TreeSitterTypeScriptElementExtractor(elementManager);
        };
    }

}
