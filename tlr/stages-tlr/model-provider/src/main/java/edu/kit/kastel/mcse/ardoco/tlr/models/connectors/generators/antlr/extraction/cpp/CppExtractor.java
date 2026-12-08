/* Licensed under MIT 2025-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.cpp;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.AntlrExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.cpp.CppElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.cpp.CppModelMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

/**
 * Sets up the ElementExtractor and ModelMapper for the C++ language.
 * Default structure frontend is tree-sitter; the ANTLR (CPP14) frontend remains available via
 * {@link StructureBackend#ANTLR} for comparison.
 */
public class CppExtractor extends AntlrExtractor {

    public enum StructureBackend {
        ANTLR, TREE_SITTER
    }

    public CppExtractor(CodeItemRepository repository, String path) {
        this(repository, path, StructureBackend.TREE_SITTER);
    }

    public CppExtractor(CodeItemRepository repository, String path, StructureBackend backend) {
        this(repository, path, backend, new CppElementStorageRegistry());
    }

    private CppExtractor(CodeItemRepository repository, String path, StructureBackend backend, CppElementStorageRegistry elementManager) {
        super(repository, path, ProgrammingLanguage.CPP, new CppModelMapper(repository, elementManager), createElementExtractor(backend, elementManager));
    }

    private static ElementExtractor createElementExtractor(StructureBackend backend, CppElementStorageRegistry elementManager) {
        return switch (backend) {
            case ANTLR -> new CppElementExtractor(elementManager);
            case TREE_SITTER -> new TreeSitterCppElementExtractor(elementManager);
        };
    }
}
