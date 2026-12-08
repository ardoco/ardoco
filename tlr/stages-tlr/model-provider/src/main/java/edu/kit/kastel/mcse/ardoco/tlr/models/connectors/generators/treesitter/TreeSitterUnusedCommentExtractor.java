/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter;

import org.antlr.v4.runtime.Token;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.CommentExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.ElementStorageRegistry;

/**
 * Placeholder {@link CommentExtractor} for the tree-sitter element extractors. They override
 * {@code ElementExtractor#extract(String)} and collect comments directly from the tree-sitter syntax tree, so the ANTLR
 * token-based comment extraction is never used. This class only satisfies the non-null constructor argument of
 * {@code ElementExtractor} and treats no token as a comment.
 */
public final class TreeSitterUnusedCommentExtractor extends CommentExtractor {

    public TreeSitterUnusedCommentExtractor(ElementStorageRegistry elementRegistry) {
        super(elementRegistry);
    }

    @Override
    protected boolean isComment(Token token) {
        return false;
    }

    @Override
    protected boolean isValidComment(String text) {
        return false;
    }

    @Override
    protected String cleanseComment(String comment) {
        return comment;
    }
}
