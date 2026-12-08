/* Licensed under MIT 2025-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.python3;

import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.AntlrExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.ElementExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.python3.Python3ElementStorageRegistry;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.mapping.python3.Python3ModelMapper;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

/**
 * Sets up the ElementExtractor and ModelMapper for the Python3 language.
 * Default structure frontend is tree-sitter; ANTLR remains available via
 * {@link StructureBackend#ANTLR}.
 */
public class Python3Extractor extends AntlrExtractor {

    public enum StructureBackend {
        ANTLR, TREE_SITTER
    }

    public Python3Extractor(CodeItemRepository repository, String path) {
        this(repository, path, StructureBackend.TREE_SITTER);
    }

    public Python3Extractor(CodeItemRepository repository, String path, StructureBackend backend) {
        this(repository, path, backend, new Python3ElementStorageRegistry());
    }

    private Python3Extractor(CodeItemRepository repository, String path, StructureBackend backend, Python3ElementStorageRegistry elementManager) {
        super(repository, path, ProgrammingLanguage.PYTHON, new Python3ModelMapper(repository, elementManager), createElementExtractor(backend,
                elementManager));
    }

    private static ElementExtractor createElementExtractor(StructureBackend backend, Python3ElementStorageRegistry elementManager) {
        return switch (backend) {
            case ANTLR -> new Python3ElementExtractor(elementManager);
            case TREE_SITTER -> new TreeSitterPythonElementExtractor(elementManager);
        };
    }

}
