/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.typescript;

import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.Token;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.extraction.CommentExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.typescript.TypeScriptElementStorageRegistry;

/**
 * Responsible for extracting comments from TypeScript code. Defines the rules for
 * valid comments and how to get only the text of the comment without the
 * delimiters.
 */
public class TypeScriptCommentExtractor extends CommentExtractor {

    public TypeScriptCommentExtractor(TypeScriptElementStorageRegistry elementRegistry) {
        super(elementRegistry);
    }

    @Override
    protected boolean isComment(Token token) {
        return token.getChannel() == Lexer.HIDDEN;
    }

    @Override
    protected boolean isValidComment(String comment) {
        return !comment.isEmpty() && (comment.startsWith("//") || comment.startsWith("/*"));
    }

    @Override
    protected String cleanseComment(String text) {
        text = text.replaceAll("^/\\*+|\\*/$", "").trim();
        text = text.replaceAll("(?m)^\\s*\\* ?", "").trim();
        text = text.replaceAll("^//", "").trim();
        text = text.replaceAll("\\s+", " ");
        return text;
    }

}
