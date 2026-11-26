/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.python;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Comment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.python.TreeSitterPythonElementExtractor;

class TreeSitterPythonCommentExtractorTest {
    private final String sourcePath = "src/test/resources/python/interface/edu/";

    @Test
    void commentExtractorAPyClassTest() {
        String filePath = sourcePath + "APyClass.py";
        List<Comment> comments = extractCommentsFromFile(filePath);
        Assertions.assertEquals(4, comments.size());

        Assertions.assertEquals(2, comments.get(0).startLine());
        Assertions.assertEquals(2, comments.get(0).endLine());
        Assertions.assertEquals("This is a Comment for AClass", comments.get(0).text());

        Assertions.assertEquals(3, comments.get(1).startLine());
        Assertions.assertEquals(3, comments.get(1).endLine());
        Assertions.assertEquals("This is an inline comment for class_variable of AClass", comments.get(1).text());

        Assertions.assertEquals(15, comments.get(2).startLine());
        Assertions.assertEquals(18, comments.get(2).endLine());
        Assertions.assertEquals("This is a multiple line comment for InnerClass1", comments.get(2).text());

        Assertions.assertEquals(31, comments.get(3).startLine());
        Assertions.assertEquals(34, comments.get(3).endLine());
        Assertions.assertEquals("This is a multiple line comment for InnerClass2", comments.get(3).text());
    }

    private List<Comment> extractCommentsFromFile(String filePath) {
        TreeSitterPythonElementExtractor extractor = new TreeSitterPythonElementExtractor();
        extractor.extractSingleRelativeFile(filePath);
        return extractor.getExtractedComments();
    }
}
