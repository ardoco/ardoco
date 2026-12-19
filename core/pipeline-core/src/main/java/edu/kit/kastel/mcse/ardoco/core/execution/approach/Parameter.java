/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field of an {@link ApproachDescriptor} that receives an approach-specific parameter. The type of the field decides how values are parsed and which
 * values can be chosen (e.g., the constants of an enum).
 * <p>
 * The field is required unless it is annotated with {@code @Nullable} or has an initializer (the initial value is the default).
 * Primitive types are not supported (use {@code Integer}, {@code Double}, or {@code Boolean}), as a missing initializer cannot be detected for them.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Parameter {
    /**
     * Returns the name of the parameter in lower-case kebab case, e.g., {@code "llm"}. It is used as option name ({@code --llm}).
     *
     * @return the name of the parameter
     */
    String name();

    /**
     * Returns a short description of the parameter, used as help text.
     *
     * @return the description of the parameter
     */
    String description();
}
