/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Comment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.TreeSitterCppElementExtractor;

/**
 * Comment texts/lines should match the ANTLR {@code CppCommentExtractorTest}.
 * Paths differ: tree-sitter stores extract-root-relative paths (e.g. {@code src/main.cpp}),
 * while the ANTLR comment test passes the full resource path into the token extractor.
 */
class TreeSitterCppCommentExtractorTest {
    private static final String SOURCE_ROOT = "src/test/resources/cpp/interface/edu/";

    @Test
    void commentExtractorMainCPPTest() {
        List<Comment> comments = commentsIn("src/main.cpp");

        Assertions.assertEquals(4, comments.size());
        Assertions.assertEquals(1, comments.get(0).startLine());
        Assertions.assertEquals(5, comments.get(0).endLine());
        Assertions.assertEquals("Simple C++ Project Author: Your Name Description: A basic C++ project with a simple structure.", comments.get(0).text());

        Assertions.assertEquals(7, comments.get(1).startLine());
        Assertions.assertEquals(7, comments.get(1).endLine());
        Assertions.assertEquals("main.cpp", comments.get(1).text());

        Assertions.assertEquals(12, comments.get(2).startLine());
        Assertions.assertEquals(12, comments.get(2).endLine());
        Assertions.assertEquals("Create a Car object", comments.get(2).text());

        Assertions.assertEquals(16, comments.get(3).startLine());
        Assertions.assertEquals(16, comments.get(3).endLine());
        Assertions.assertEquals("Create a Person object", comments.get(3).text());
    }

    @Test
    void commentExtractorEntitiesCPPTest() {
        List<Comment> comments = commentsIn("src/Entities.cpp");
        Assertions.assertEquals(1, comments.size());
        Assertions.assertEquals(2, comments.get(0).startLine());
        Assertions.assertEquals(2, comments.get(0).endLine());
        Assertions.assertEquals("Entities.cpp", comments.get(0).text());
    }

    @Test
    void commentExtractorEntitiesHTest() {
        List<Comment> comments = commentsIn("include/Entities.h");
        Assertions.assertEquals(2, comments.size());
        Assertions.assertEquals(1, comments.get(0).startLine());
        Assertions.assertEquals(1, comments.get(0).endLine());
        Assertions.assertEquals("Entities.h", comments.get(0).text());
        Assertions.assertEquals(49, comments.get(1).startLine());
        Assertions.assertEquals(49, comments.get(1).endLine());
        Assertions.assertEquals("ENTITIES_H", comments.get(1).text());
    }

    private List<Comment> commentsIn(String relativePath) {
        TreeSitterCppElementExtractor extractor = new TreeSitterCppElementExtractor();
        extractor.extract(SOURCE_ROOT);
        List<Comment> filtered = new ArrayList<>();
        for (Comment comment : extractor.getExtractedComments()) {
            if (comment.path().replace('\\', '/').endsWith(relativePath)) {
                filtered.add(comment);
            }
        }
        return filtered;
    }
}
