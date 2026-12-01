/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

/**
 * Thrown if the user's input is invalid, e.g., a missing file or a malformed configuration. The command-line interface reports the message and exits with
 * {@link ArdocoCli#EXIT_USAGE}.
 */
public class InvalidInputException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates a new exception.
     *
     * @param message the message shown to the user
     */
    public InvalidInputException(String message) {
        super(message);
    }

    /**
     * Creates a new exception.
     *
     * @param message the message shown to the user
     * @param cause   the cause
     */
    public InvalidInputException(String message, Throwable cause) {
        super(message, cause);
    }
}
