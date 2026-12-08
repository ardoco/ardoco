/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field of an {@link ApproachDescriptor} that receives a standard input of the approach. The option names and the default description come from the
 * {@link InputKind}; the field type has to match {@link InputKind#fieldType()}.
 * <p>
 * The field is required unless it is annotated with {@code @Nullable} or has an initializer. Its type is never primitive.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Input {
    /**
     * Returns the kind of the input.
     *
     * @return the kind of the input
     */
    InputKind value();

    /**
     * Returns a description of the input. An empty string means that the {@link InputKind#defaultDescription() default description} of the kind is used.
     *
     * @return the description of the input
     */
    String description() default "";
}
