/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an {@link ApproachDescriptor} and names the approach it describes.
 * <p>
 * The name is used as command name (e.g., by the command-line interface), so it has to be unique among all approaches and should be written in lower-case
 * kebab case (e.g., {@code "transarc"}).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Approach {
    /**
     * Returns the name of the approach, e.g., {@code "transarc"}.
     *
     * @return the name of the approach
     */
    String name();

    /**
     * Returns a short description of the approach, used as help text.
     *
     * @return the description of the approach
     */
    String description();
}
