/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import org.eclipse.collections.api.list.ImmutableList;

/**
 * Thrown if approach descriptors are declared incorrectly, e.g., if a field has an unsupported type or two approaches share a name.
 */
public class InvalidApproachException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final transient ImmutableList<String> problems;

    /**
     * Creates a new exception.
     *
     * @param problems the problems found, must not be empty
     */
    public InvalidApproachException(ImmutableList<String> problems) {
        super("Invalid approach descriptors:" + System.lineSeparator() + "- " + problems.makeString(System.lineSeparator() + "- "));
        this.problems = problems;
    }

    /**
     * Returns the problems found.
     *
     * @return the problems
     */
    public ImmutableList<String> problems() {
        return this.problems;
    }
}
