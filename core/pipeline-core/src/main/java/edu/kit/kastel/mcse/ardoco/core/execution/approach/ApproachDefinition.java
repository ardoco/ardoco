/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.eclipse.collections.api.bag.MutableBag;
import org.eclipse.collections.api.factory.Bags;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.jspecify.annotations.Nullable;

/**
 * The validated definition of an approach: its name, description, and annotated fields, read from an {@link ApproachDescriptor} class by reflection.
 * <p>
 * Supported field types: inputs as given by {@link InputKind#fieldType()}; parameters of type {@link String}, {@link Integer}, {@link Double},
 * {@link Boolean}, {@link Path}, enums, and {@link List} of {@link String} or of an enum. Primitive types are rejected.
 */
public final class ApproachDefinition {
    private static final ImmutableList<Class<?>> PARAMETER_TYPES = Lists.immutable.of(String.class, Integer.class, Double.class, Boolean.class, Path.class);
    private static final String OPTION_PREFIX = "--";

    private final Class<? extends ApproachDescriptor> type;
    private final Constructor<? extends ApproachDescriptor> constructor;
    private final String name;
    private final String description;
    private final ImmutableList<ApproachField> fields;

    private ApproachDefinition(Class<? extends ApproachDescriptor> type, Constructor<? extends ApproachDescriptor> constructor, String name, String description,
            ImmutableList<ApproachField> fields) {
        this.type = type;
        this.constructor = constructor;
        this.name = name;
        this.description = description;
        this.fields = fields;
    }

    /**
     * Reads and validates the definition of the given descriptor class. The class is instantiated once to read the default values of the fields.
     *
     * @param type the descriptor class
     * @return the definition
     * @throws InvalidApproachException if the descriptor is declared incorrectly
     */
    public static ApproachDefinition of(Class<? extends ApproachDescriptor> type) {
        MutableList<String> problems = Lists.mutable.empty();
        String prefix = type.getName() + ": ";

        Approach approach = type.getAnnotation(Approach.class);
        String name = type.getName();
        String description = "";
        if (approach == null) {
            problems.add(prefix + "missing @" + Approach.class.getSimpleName() + " annotation");
        } else {
            name = approach.name();
            description = approach.description();
            if (!isKebabCase(name)) {
                problems.add(prefix + "approach name '" + name + "' is not lower-case kebab case");
            }
            if (description.isBlank()) {
                problems.add(prefix + "approach description is blank");
            }
        }

        Constructor<? extends ApproachDescriptor> constructor = findConstructor(type, prefix, problems);
        ApproachDescriptor prototype = constructor == null ? null : instantiate(constructor, prefix, problems);

        MutableList<ApproachField> fields = Lists.mutable.empty();
        for (Field field : annotatedFields(type)) {
            ApproachField approachField = analyzeField(field, prototype, prefix, problems);
            if (approachField != null) {
                fields.add(approachField);
            }
        }
        validateFieldSet(fields, prefix, problems);

        if (!problems.isEmpty() || constructor == null) {
            throw new InvalidApproachException(problems.toImmutable());
        }
        return new ApproachDefinition(type, constructor, name, description, fields.toImmutable());
    }

    /**
     * Returns the name of the approach (the command name).
     *
     * @return the name
     */
    public String name() {
        return this.name;
    }

    /**
     * Returns the description of the approach.
     *
     * @return the description
     */
    public String description() {
        return this.description;
    }

    /**
     * Returns the descriptor class.
     *
     * @return the descriptor class
     */
    public Class<? extends ApproachDescriptor> type() {
        return this.type;
    }

    /**
     * Returns all annotated fields in declaration order (fields of superclasses first).
     *
     * @return all annotated fields
     */
    public ImmutableList<ApproachField> fields() {
        return this.fields;
    }

    /**
     * Returns the fields annotated with {@link Input}.
     *
     * @return the input fields
     */
    public ImmutableList<ApproachField> inputs() {
        return this.fields.select(ApproachField::isInput);
    }

    /**
     * Returns the fields annotated with {@link Parameter}.
     *
     * @return the parameter fields
     */
    public ImmutableList<ApproachField> parameters() {
        return this.fields.reject(ApproachField::isInput);
    }

    /**
     * Returns the field that receives the given input kind, if the approach uses it.
     *
     * @param inputKind the input kind
     * @return the field or empty
     */
    public Optional<ApproachField> input(InputKind inputKind) {
        return Optional.ofNullable(this.inputs().detect(field -> field.inputKind() == inputKind));
    }

    /**
     * Returns the field with the given {@link ApproachField#name() name}, if any.
     *
     * @param fieldName the name of the input or parameter, e.g., {@code documentation} or {@code llm}
     * @return the field or empty
     */
    public Optional<ApproachField> field(String fieldName) {
        return Optional.ofNullable(this.fields.detect(field -> field.name().equals(fieldName)));
    }

    /**
     * Creates a new descriptor instance. Use a new instance for each run, as the instance holds the values of that run.
     *
     * @return a new descriptor instance
     */
    public ApproachDescriptor newInstance() {
        try {
            return this.constructor.newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Cannot instantiate approach descriptor " + this.type.getName(), e);
        }
    }

    @Override
    public String toString() {
        return this.name + " (" + this.type.getName() + ")";
    }

    private static @Nullable Constructor<? extends ApproachDescriptor> findConstructor(Class<? extends ApproachDescriptor> type, String prefix,
            MutableList<String> problems) {
        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            problems.add(prefix + "descriptor must be a concrete class");
            return null;
        }
        try {
            Constructor<? extends ApproachDescriptor> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor;
        } catch (NoSuchMethodException e) {
            problems.add(prefix + "descriptor needs a no-argument constructor");
        } catch (RuntimeException e) {
            problems.add(prefix + "cannot access the no-argument constructor: " + e.getMessage());
        }
        return null;
    }

    private static @Nullable ApproachDescriptor instantiate(Constructor<? extends ApproachDescriptor> constructor, String prefix,
            MutableList<String> problems) {
        try {
            return constructor.newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException | RuntimeException e) {
            problems.add(prefix + "cannot instantiate descriptor: " + e);
            return null;
        }
    }

    private static MutableList<Field> annotatedFields(Class<?> type) {
        MutableList<Field> fields = Lists.mutable.empty();
        Class<?> superclass = type.getSuperclass();
        if (superclass != null && superclass != Object.class) {
            fields.addAll(annotatedFields(superclass));
        }
        for (Field field : type.getDeclaredFields()) {
            if (field.isAnnotationPresent(Input.class) || field.isAnnotationPresent(Parameter.class)) {
                fields.add(field);
            }
        }
        return fields;
    }

    private static @Nullable ApproachField analyzeField(Field field, @Nullable ApproachDescriptor prototype, String prefix, MutableList<String> problems) {
        String fieldPrefix = prefix + "field '" + field.getName() + "': ";
        Input input = field.getAnnotation(Input.class);
        Parameter parameter = field.getAnnotation(Parameter.class);
        if (input != null && parameter != null) {
            problems.add(fieldPrefix + "must not be annotated with both @Input and @Parameter");
            return null;
        }
        int modifiers = field.getModifiers();
        if (Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers)) {
            problems.add(fieldPrefix + "must be neither static nor final");
            return null;
        }
        boolean nullable = isNullable(field);

        int problemCount = problems.size();
        FieldDeclaration declaration;
        if (input != null) {
            declaration = inputDeclaration(field, input, fieldPrefix, problems);
        } else if (parameter != null) {
            declaration = parameterDeclaration(field, parameter, fieldPrefix, problems);
        } else {
            throw new IllegalArgumentException(fieldPrefix + "is annotated with neither @Input nor @Parameter");
        }
        Class<?> elementType = declaration.elementType();
        ImmutableList<Enum<?>> enumConstants = enumConstants(elementType, fieldPrefix, problems);

        Object defaultValue = prototype == null ? null : readDefault(field, prototype, fieldPrefix, problems);
        if (problems.size() > problemCount) {
            return null;
        }
        return new ApproachField(field, declaration.kind(), declaration.inputKind(), declaration.name(), declaration.optionNames(), declaration.description(),
                elementType, enumConstants, nullable, defaultValue);
    }

    private record FieldDeclaration(ApproachField.Kind kind, @Nullable InputKind inputKind, String name, ImmutableList<String> optionNames, String description,
                                    Class<?> elementType) {
    }

    private static FieldDeclaration inputDeclaration(Field field, Input input, String fieldPrefix, MutableList<String> problems) {
        InputKind inputKind = input.value();
        String description = input.description().isBlank() ? inputKind.defaultDescription() : input.description();
        if (field.getType() != inputKind.fieldType()) {
            problems.add(fieldPrefix + "input " + inputKind + " requires type " + inputKind.fieldType().getName() + " but is " + field.getType().getName());
        }
        return new FieldDeclaration(ApproachField.Kind.INPUT, inputKind, inputKind.longOption().substring(OPTION_PREFIX.length()), inputKind.optionNames(),
                description, field.getType());
    }

    private static FieldDeclaration parameterDeclaration(Field field, Parameter parameter, String fieldPrefix, MutableList<String> problems) {
        String name = parameter.name();
        String description = parameter.description();
        if (!isKebabCase(name)) {
            problems.add(fieldPrefix + "parameter name '" + name + "' is not lower-case kebab case");
        }
        if (description.isBlank()) {
            problems.add(fieldPrefix + "parameter description is blank");
        }
        Class<?> elementType = parameterElementType(field, fieldPrefix, problems);
        return new FieldDeclaration(ApproachField.Kind.PARAMETER, null, name, Lists.immutable.of(OPTION_PREFIX + name), description, elementType);
    }

    private static ImmutableList<Enum<?>> enumConstants(Class<?> elementType, String fieldPrefix, MutableList<String> problems) {
        if (!elementType.isEnum()) {
            return Lists.immutable.empty();
        }
        Object[] constants = elementType.getEnumConstants();
        ImmutableList<Enum<?>> enumConstants = constants == null ?
                Lists.immutable.empty() :
                Lists.immutable.of(constants).collect(constant -> (Enum<?>) constant);
        if (enumConstants.isEmpty()) {
            problems.add(fieldPrefix + "enum " + elementType.getName() + " has no constants");
        }
        return enumConstants;
    }

    private static Class<?> parameterElementType(Field field, String fieldPrefix, MutableList<String> problems) {
        Class<?> type = field.getType();
        if (type.isPrimitive()) {
            problems.add(fieldPrefix + "unsupported primitive type " + type.getName() + "; use " + boxedName(type) + " instead");
            return type;
        }
        if (PARAMETER_TYPES.contains(type) || type.isEnum()) {
            return type;
        }
        if (type == List.class) {
            Type genericType = field.getGenericType();
            if (genericType instanceof ParameterizedType parameterizedType && parameterizedType
                    .getActualTypeArguments()[0] instanceof Class<?> element && (element == String.class || element.isEnum())) {
                return element;
            }
            problems.add(fieldPrefix + "unsupported list type " + genericType.getTypeName() + "; supported are lists of String or of an enum");
            return type;
        }
        problems.add(fieldPrefix + "unsupported parameter type " + type.getName());
        return type;
    }

    private static String boxedName(Class<?> primitive) {
        return switch (primitive.getName()) {
            case "int" -> "Integer";
            case "boolean" -> "Boolean";
            case "double" -> "Double";
            default -> primitive.getName().substring(0, 1).toUpperCase(Locale.ROOT) + primitive.getName().substring(1);
        };
    }

    private static @Nullable Object readDefault(Field field, ApproachDescriptor prototype, String fieldPrefix, MutableList<String> problems) {
        try {
            field.setAccessible(true);
            return field.get(prototype);
        } catch (IllegalAccessException | RuntimeException e) {
            problems.add(fieldPrefix + "cannot access field: " + e.getMessage());
            return null;
        }
    }

    private static boolean isNullable(Field field) {
        return Lists.immutable.of(field.getAnnotatedType().getAnnotations()).anySatisfy(Nullable.class::isInstance) || Lists.immutable.of(field
                .getAnnotations()).anySatisfy(Nullable.class::isInstance);
    }

    /**
     * Checks for lower-case kebab case: segments of lower-case letters and digits separated by single dashes, starting with a letter.
     */
    private static boolean isKebabCase(String text) {
        if (text.isEmpty() || !isLowerCaseLetter(text.charAt(0)) || text.charAt(text.length() - 1) == '-') {
            return false;
        }
        for (int i = 1; i < text.length(); i++) {
            char character = text.charAt(i);
            boolean valid = isLowerCaseLetter(character) || character >= '0' && character <= '9' || character == '-' && text.charAt(i - 1) != '-';
            if (!valid) {
                return false;
            }
        }
        return true;
    }

    private static boolean isLowerCaseLetter(char character) {
        return character >= 'a' && character <= 'z';
    }

    private static void validateFieldSet(MutableList<ApproachField> fields, String prefix, MutableList<String> problems) {
        for (InputKind inputKind : InputKind.values()) {
            int count = fields.count(field -> field.isInput() && field.inputKind() == inputKind);
            if (count > 1) {
                problems.add(prefix + "more than one field for input " + inputKind);
            }
        }

        ImmutableList<String> standardOptions = Lists.immutable.of(InputKind.values()).flatCollect(InputKind::allOptionNames);
        MutableBag<String> optionNames = Bags.mutable.empty();
        for (ApproachField field : fields) {
            if (field.isInput()) {
                optionNames.addAll(field.inputKind().allOptionNames().castToList());
            } else {
                optionNames.addAll(field.optionNames().castToList());
                field.optionNames()
                        .select(standardOptions::contains)
                        .collect(option -> prefix + "parameter option " + option + " is reserved for a standard input")
                        .into(problems);
            }
        }
        optionNames.selectDuplicates().toSortedSet().collect(option -> prefix + "duplicate option name " + option).into(problems);
    }
}
