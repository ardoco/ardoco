/* Licensed under MIT 2025-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.management.commentmatching;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Comment;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.antlr.elements.Element;

/**
 * Responsible for matching comments to structural elements.
 * The matching is based on the line distance between the comment and the
 * element.
 * The rules for what is considered the closest elements must be implemented in
 * the subclasses.
 */
@Deterministic
public class CommentMatcher {

    public void matchComments(List<Comment> comments, List<Element> allElements) {
        if (comments == null || comments.isEmpty() || allElements == null || allElements.isEmpty()) {
            return;
        }
        // Index by path so each comment only scans same-file elements (same filter as before, O(n) not O(n²)).
        Map<String, List<Element>> elementsByPath = new LinkedHashMap<>();
        for (Element element : allElements) {
            elementsByPath.computeIfAbsent(element.getIdentifier().path(), key -> new ArrayList<>()).add(element);
        }

        for (Comment comment : comments) {
            List<Element> samePath = elementsByPath.get(comment.path());
            if (samePath == null || samePath.isEmpty()) {
                continue;
            }
            Element closestElement = findClosestElement(comment, samePath);
            if (closestElement != null) {
                setCommentToElement(closestElement, comment);
            }
        }
    }

    private @Nullable Element findClosestElement(Comment comment, List<Element> candidates) {
        int closestLineDifferenceSoFar = Integer.MAX_VALUE;
        Element closestElement = null;

        for (Element element : candidates) {
            int calculatedLineDifference = calculateDistance(comment, element);
            if (calculatedLineDifference < closestLineDifferenceSoFar) {
                closestLineDifferenceSoFar = calculatedLineDifference;
                closestElement = element;
            }
        }
        return closestElement;
    }

    private void setCommentToElement(Element element, Comment comment) {
        element.setComment(comment.text());
    }

    private int calculateDistance(Comment comment, Element element) {
        int elementStartLine = element.getStartLine();
        int commentStartLine = comment.startLine();
        int commentEndLine = comment.endLine();

        return calculateDifference(elementStartLine, commentStartLine, commentEndLine);
    }

    protected int calculateDifference(int elementStartLine, int commentStartLine, int commentEndLine) {
        // default max value
        int lineDifference = Integer.MAX_VALUE;
        // Comments Ideally just before Element
        if (commentStartLine == elementStartLine + 1) {
            return 0;
        }

        // Comment before element
        if (commentStartLine <= elementStartLine) {
            lineDifference = Math.abs(elementStartLine - commentEndLine);
        }
        return lineDifference;
    }
}
