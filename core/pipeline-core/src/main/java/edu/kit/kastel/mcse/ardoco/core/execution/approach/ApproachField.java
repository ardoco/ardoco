/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.lang.reflect.Field;
import java.util.List;

import org.eclipse.collections.api.list.ImmutableList;
import org.jspecify.annotations.Nullable;

/**
 * An annotated field of an {@link ApproachDescriptor}, i.e., an {@link Input} or a {@link Parameter}. Front ends use it to build their options (names,
 * description, type, choices, default) and to set the parsed values on a descriptor instance.
 */
public final class ApproachField {

    /**
     * Whether the field is a standard input or an approach-specific parameter.
     */
    public enum Kind {
        /** A field annotated with {@link Input}. */
        INPUT,
        /** A field annotated with {@link Parameter}. */
        PARAMETER
    }

    private final Field field;
    private final Kind kind;
    private final @Nullable InputKind inputKind;
    private final String name;
    private final ImmutableList<String> optionNames;
    private final String description;
    private final Class<?> elementType;
    private final ImmutableList<Enum<?>> enumConstants;
    private final boolean nullable;
    private final boolean required;
    private final @Nullable Object defaultValue;

    @SuppressWarnings("java:S107")
    ApproachField(Field field, Kind kind, @Nullable InputKind inputKind, String name, ImmutableList<String> optionNames, String description,
            Class<?> elementType, ImmutableList<Enum<?>> enumConstants, boolean nullable, @Nullable Object defaultValue) {
        this.field = field;
        this.kind = kind;
        this.inputKind = inputKind;
        this.name = name;
        this.optionNames = optionNames;
        this.description = description;
        this.elementType = elementType;
        this.enumConstants = enumConstants;
        this.nullable = nullable;
        this.required = !nullable && defaultValue == null;
        this.defaultValue = defaultValue;
    }

    /**
     * Returns whether this field is an input or a parameter.
     *
     * @return the kind of the field
     */
    public Kind kind() {
        return this.kind;
    }

    /**
     * Returns whether this field is a standard input ({@link Input}).
     *
     * @return true if this field is an input
     */
    public boolean isInput() {
        return this.kind == Kind.INPUT;
    }

    /**
     * Returns the input kind of this field.
     *
     * @return the input kind
     * @throws IllegalStateException if this field is not an input
     */
    public InputKind inputKind() {
        if (this.inputKind == null) {
            throw new IllegalStateException("Field " + this.field.getName() + " is not an input");
        }
        return this.inputKind;
    }

    /**
     * Returns the name of the field as seen by users: the parameter name for parameters (e.g., {@code llm}), the long option name without dashes for inputs
     * (e.g., {@code documentation}).
     *
     * @return the name
     */
    public String name() {
        return this.name;
    }

    /**
     * Returns the name of the Java field.
     *
     * @return the name of the Java field
     */
    public String fieldName() {
        return this.field.getName();
    }

    /**
     * Returns the option names, e.g., {@code [-d, --documentation]} or {@code [--llm]}. For {@link InputKind#ARCHITECTURE_MODEL}, the format option
     * {@link InputKind#MODEL_FORMAT_OPTION} is not included.
     *
     * @return the option names
     */
    public ImmutableList<String> optionNames() {
        return this.optionNames;
    }

    /**
     * Returns the description (help text).
     *
     * @return the description
     */
    public String description() {
        return this.description;
    }

    /**
     * Returns the declared Java type of the field, e.g., {@code int}, {@link java.nio.file.Path}, {@link List}, or an enum.
     *
     * @return the type of the field
     */
    public Class<?> type() {
        return this.field.getType();
    }

    /**
     * Returns whether the field is a {@link List}.
     *
     * @return true if the field is a list
     */
    public boolean isList() {
        return this.field.getType() == List.class;
    }

    /**
     * Returns the element type for lists ({@code E} of {@code List<E>}), otherwise the {@link #type() type} of the field.
     *
     * @return the element type
     */
    public Class<?> elementType() {
        return this.elementType;
    }

    /**
     * Returns whether the values are enum constants, i.e., the field is an enum or a list of an enum.
     *
     * @return true if the values are enum constants
     */
    public boolean isEnum() {
        return this.elementType.isEnum();
    }

    /**
     * Returns the selectable enum constants if {@link #isEnum()}, otherwise an empty list.
     *
     * @return the enum constants
     */
    public ImmutableList<Enum<?>> enumConstants() {
        return this.enumConstants;
    }

    /**
     * Returns whether the field may be null (annotated with {@code @Nullable}).
     *
     * @return true if the field is nullable
     */
    public boolean isNullable() {
        return this.nullable;
    }

    /**
     * Returns whether a value has to be provided: the field is neither {@code @Nullable} nor has it an initial value.
     *
     * @return true if the field is required
     */
    public boolean isRequired() {
        return this.required;
    }

    /**
     * Returns the default value, i.e., the value of the field in a new descriptor instance. Null if there is none.
     *
     * @return the default value or null
     */
    public @Nullable Object defaultValue() {
        return this.defaultValue;
    }

    /**
     * Returns the current value of the field in the given descriptor instance.
     *
     * @param descriptor the descriptor instance
     * @return the value of the field
     */
    public @Nullable Object get(ApproachDescriptor descriptor) {
        checkInstance(descriptor);
        try {
            return this.field.get(descriptor);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read field " + this.field.getName(), e);
        }
    }

    /**
     * Sets the field in the given descriptor instance. Lists are copied into an unmodifiable list.
     *
     * @param descriptor the descriptor instance
     * @param value      the value; null only if the field {@link #isNullable() is nullable}
     * @throws IllegalArgumentException if the value does not match the type of the field
     */
    public void set(ApproachDescriptor descriptor, @Nullable Object value) {
        checkInstance(descriptor);
        try {
            this.field.set(descriptor, checkValue(value));
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot write field " + this.field.getName(), e);
        }
    }

    private void checkInstance(ApproachDescriptor descriptor) {
        if (!this.field.getDeclaringClass().isInstance(descriptor)) {
            throw new IllegalArgumentException("Descriptor " + descriptor.getClass().getName() + " does not declare field " + this.field.getName());
        }
    }

    private @Nullable Object checkValue(@Nullable Object value) {
        if (value == null) {
            if (!this.nullable) {
                throw new IllegalArgumentException("Field " + this.field.getName() + " must not be null");
            }
            return null;
        }
        if (this.isList()) {
            return this.checkList(value);
        }
        if (!this.field.getType().isInstance(value)) {
            throw new IllegalArgumentException("Field " + this.field.getName() + " requires type " + this.field.getType().getName() + ", got " + value
                    .getClass()
                    .getName());
        }
        return value;
    }

    private List<?> checkList(Object value) {
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field " + this.field.getName() + " requires a list, got " + value.getClass().getName());
        }
        for (Object element : list) {
            if (!this.elementType.isInstance(element)) {
                throw new IllegalArgumentException("Field " + this.field.getName() + " requires elements of type " + this.elementType
                        .getName() + ", got " + (element == null ? "null" : element.getClass().getName()));
            }
        }
        return List.copyOf(list);
    }

    @Override
    public String toString() {
        return this.field.getDeclaringClass().getSimpleName() + "." + this.field.getName() + this.optionNames;
    }
}
