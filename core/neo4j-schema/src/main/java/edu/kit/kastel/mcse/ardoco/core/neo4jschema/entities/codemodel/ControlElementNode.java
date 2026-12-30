/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.codemodel;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * Graph node with the label {@code ControlElement} for a control element (for example a method) of a code model. It keeps the first and last source
 * line ({@code -1} when unknown) and the names of the called methods; a missing list of callee names stays missing, so it is read back as it was.
 */
@Node("ControlElement")
public class ControlElementNode extends CodeItemNode {

    private int startLine = -1;
    private int endLine = -1;
    private @Nullable List<String> calleeNames;

    public ControlElementNode(String name, String ardocoId) {
        super(name, ardocoId);
    }

    protected ControlElementNode() {
    }

    public int getStartLine() {
        return startLine;
    }

    public void setStartLine(int startLine) {
        this.startLine = startLine;
    }

    public int getEndLine() {
        return endLine;
    }

    public void setEndLine(int endLine) {
        this.endLine = endLine;
    }

    public @Nullable List<String> getCalleeNames() {
        return calleeNames;
    }

    public void setCalleeNames(@Nullable List<String> calleeNames) {
        this.calleeNames = calleeNames;
    }
}
