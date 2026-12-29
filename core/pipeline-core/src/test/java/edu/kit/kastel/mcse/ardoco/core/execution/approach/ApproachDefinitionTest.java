/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.execution.approach.ExampleApproachDescriptor.Strategy;
import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;

class ApproachDefinitionTest {

    @Test
    void readsNameDescriptionAndFieldsInDeclarationOrder() {
        var definition = ApproachDefinition.of(ExampleApproachDescriptor.class);

        assertThat(definition.name()).isEqualTo("test-example");
        assertThat(definition.description()).isEqualTo("Example approach for tests");
        assertThat(definition.type()).isEqualTo(ExampleApproachDescriptor.class);
        assertThat(definition.inputs().collect(ApproachField::name)).containsExactly("documentation", "model", "code");
        assertThat(definition.parameters().collect(ApproachField::name)).containsExactly("strategy", "fallback-strategies", "labels", "label", "iterations",
                "limit", "threshold", "weight", "verbose-output", "enabled", "extra-file");
    }

    @Test
    void inputsUseOptionNamesAndDescriptionsOfTheirKind() {
        var definition = ApproachDefinition.of(ExampleApproachDescriptor.class);

        var documentation = definition.input(InputKind.TEXT).orElseThrow();
        assertThat(documentation.kind()).isEqualTo(ApproachField.Kind.INPUT);
        assertThat(documentation.optionNames()).containsExactly("-d", "--documentation");
        assertThat(documentation.description()).isEqualTo(InputKind.TEXT.defaultDescription());
        assertThat(documentation.type()).isEqualTo(Path.class);
        assertThat(documentation.isRequired()).isTrue();

        var model = definition.input(InputKind.ARCHITECTURE_MODEL).orElseThrow();
        assertThat(model.optionNames()).containsExactly("-m", "--model");
        assertThat(model.type()).isEqualTo(ArchitectureInput.class);
        assertThat(model.isNullable()).isTrue();
        assertThat(model.isRequired()).isFalse();
        assertThat(model.defaultValue()).isNull();

        var code = definition.input(InputKind.CODE).orElseThrow();
        assertThat(code.optionNames()).containsExactly("-c", "--code");
        assertThat(code.description()).isEqualTo("Code of the example");
    }

    @Test
    void readsEnumParameters() {
        var strategy = ApproachDefinition.of(ExampleApproachDescriptor.class).field("strategy").orElseThrow();

        assertThat(strategy.kind()).isEqualTo(ApproachField.Kind.PARAMETER);
        assertThat(strategy.optionNames()).containsExactly("--strategy");
        assertThat(strategy.description()).isEqualTo("The main strategy");
        assertThat(strategy.isEnum()).isTrue();
        assertThat(strategy.isList()).isFalse();
        assertThat(strategy.elementType()).isEqualTo(Strategy.class);
        assertThat(strategy.enumConstants()).containsExactly(Strategy.FAST, Strategy.THOROUGH, Strategy.RANDOM);
        assertThat(strategy.isRequired()).isTrue();
        assertThat(strategy.defaultValue()).isNull();
    }

    @Test
    void readsListParametersWithDefaults() {
        var definition = ApproachDefinition.of(ExampleApproachDescriptor.class);

        var fallback = definition.field("fallback-strategies").orElseThrow();
        assertThat(fallback.isList()).isTrue();
        assertThat(fallback.type()).isEqualTo(List.class);
        assertThat(fallback.elementType()).isEqualTo(Strategy.class);
        assertThat(fallback.enumConstants()).containsExactly(Strategy.FAST, Strategy.THOROUGH, Strategy.RANDOM);
        assertThat(fallback.isRequired()).isFalse();
        assertThat(fallback.defaultValue()).isEqualTo(List.of(Strategy.FAST));

        var labels = definition.field("labels").orElseThrow();
        assertThat(labels.isList()).isTrue();
        assertThat(labels.elementType()).isEqualTo(String.class);
        assertThat(labels.isEnum()).isFalse();
        assertThat(labels.enumConstants()).isEmpty();
        assertThat(labels.defaultValue()).isEqualTo(List.of());
    }

    @Test
    void distinguishesRequiredOptionalAndDefaults() {
        var definition = ApproachDefinition.of(ExampleApproachDescriptor.class);

        assertThat(definition.fields().select(ApproachField::isRequired).collect(ApproachField::name)).containsExactly("documentation", "strategy", "weight");
        assertThat(definition.field("label").orElseThrow().defaultValue()).isEqualTo("default");
        assertThat(definition.field("iterations").orElseThrow().defaultValue()).isEqualTo(3);
        assertThat(definition.field("iterations").orElseThrow().type()).isEqualTo(Integer.class);
        assertThat(definition.field("threshold").orElseThrow().defaultValue()).isEqualTo(0.5);
        assertThat(definition.field("verbose-output").orElseThrow().defaultValue()).isEqualTo(false);
        assertThat(definition.field("enabled").orElseThrow().defaultValue()).isEqualTo(true);
        assertThat(definition.field("limit").orElseThrow().isNullable()).isTrue();
        assertThat(definition.field("limit").orElseThrow().defaultValue()).isNull();
        assertThat(definition.field("extra-file").orElseThrow().isRequired()).isFalse();
    }

    @Test
    void setsValuesAndCreatesRunnerFromFreshInstance() {
        var definition = ApproachDefinition.of(ExampleApproachDescriptor.class);
        var descriptor = definition.newInstance();
        var architecture = new ArchitectureInput(Path.of("model.repository"), ModelFormat.PCM);

        definition.field("documentation").orElseThrow().set(descriptor, Path.of("doc.txt"));
        definition.field("model").orElseThrow().set(descriptor, architecture);
        definition.field("strategy").orElseThrow().set(descriptor, Strategy.THOROUGH);
        definition.field("fallback-strategies").orElseThrow().set(descriptor, List.of(Strategy.RANDOM, Strategy.FAST));
        definition.field("iterations").orElseThrow().set(descriptor, 7);
        definition.field("weight").orElseThrow().set(descriptor, 1.5);

        ArdocoRunner runner = descriptor.create("project", SortedMaps.immutable.empty(), Path.of("out"));
        assertThat(runner.isSetUp()).isTrue();
        var created = ((ExampleApproachDescriptor.ExampleRunner) runner).descriptor();
        assertThat(created.documentation()).isEqualTo(Path.of("doc.txt"));
        assertThat(created.model()).isEqualTo(architecture);
        assertThat(created.strategy()).isEqualTo(Strategy.THOROUGH);
        assertThat(created.fallbackStrategies()).containsExactly(Strategy.RANDOM, Strategy.FAST);
        assertThat(definition.field("iterations").orElseThrow().get(descriptor)).isEqualTo(7);

        var fresh = definition.newInstance();
        assertThat(fresh).isNotSameAs(descriptor);
        assertThat(definition.field("iterations").orElseThrow().get(fresh)).isEqualTo(3);
        assertThat(definition.field("documentation").orElseThrow().get(fresh)).isNull();
    }

    @Test
    void rejectsValuesOfWrongType() {
        var definition = ApproachDefinition.of(ExampleApproachDescriptor.class);
        var descriptor = definition.newInstance();

        var strategy = definition.field("strategy").orElseThrow();
        assertThatThrownBy(() -> strategy.set(descriptor, "FAST")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> strategy.set(descriptor, null)).isInstanceOf(IllegalArgumentException.class);
        var fallback = definition.field("fallback-strategies").orElseThrow();
        var fastNames = List.of("FAST");
        assertThatThrownBy(() -> fallback.set(descriptor, fastNames)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fallback.set(descriptor, Strategy.FAST)).isInstanceOf(IllegalArgumentException.class);
        var iterations = definition.field("iterations").orElseThrow();
        assertThatThrownBy(() -> iterations.set(descriptor, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> iterations.set(descriptor, 1.0)).isInstanceOf(IllegalArgumentException.class);
        var limit = definition.field("limit").orElseThrow();
        limit.set(descriptor, null);
        assertThat(limit.get(descriptor)).isNull();
        var other = new MinimalApproachDescriptor();
        assertThatThrownBy(() -> iterations.set(other, 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void descriptorsReportNoProblemsByDefault() {
        assertThat(ApproachDefinition.of(MinimalApproachDescriptor.class).newInstance().validate()).isEmpty();
    }

    @Test
    void rejectsMissingApproachAnnotation() {
        assertProblem(MissingAnnotation.class, "missing @Approach");
    }

    @Test
    void rejectsInvalidNames() {
        assertProblem(InvalidApproachName.class, "approach name 'Invalid Name' is not lower-case kebab case");
        assertProblem(InvalidParameterName.class, "parameter name 'camelCase' is not lower-case kebab case");
    }

    @Test
    void rejectsUnsupportedParameterTypes() {
        assertProblem(UnsupportedType.class, "unsupported parameter type java.util.Map");
        assertProblem(UnsupportedListType.class, "unsupported list type java.util.List<java.nio.file.Path>");
        assertProblem(RawListType.class, "unsupported list type java.util.List");
        assertProblem(PrimitiveInt.class, "unsupported primitive type int; use Integer instead");
        assertProblem(PrimitiveBoolean.class, "unsupported primitive type boolean; use Boolean instead");
        assertProblem(PrimitiveDouble.class, "unsupported primitive type double; use Double instead");
    }

    @Test
    void rejectsEnumWithoutConstants() {
        assertProblem(EmptyEnumParameter.class, "has no constants");
    }

    @Test
    void rejectsMoreThanOneFieldPerInputKind() {
        assertProblem(TwoTextInputs.class, "more than one field for input TEXT");
    }

    @Test
    void rejectsWrongTypesForInputKinds() {
        assertProblem(TextAsString.class, "input TEXT requires type java.nio.file.Path but is java.lang.String");
        assertProblem(CodeAsString.class, "input CODE requires type java.nio.file.Path but is java.lang.String");
        assertProblem(ModelAsPath.class, "input ARCHITECTURE_MODEL requires type " + ArchitectureInput.class.getName() + " but is java.nio.file.Path");
    }

    @Test
    void rejectsDuplicateOptionNames() {
        assertProblem(DuplicateParameters.class, "duplicate option name --level");
        assertProblem(ParameterShadowsInput.class, "parameter option --model-format is reserved for a standard input");
        assertProblem(ParameterShadowsInput.class, "duplicate option name --model-format");
    }

    @Test
    void rejectsInvalidFieldsAndClasses() {
        assertProblem(BothAnnotations.class, "must not be annotated with both @Input and @Parameter");
        assertProblem(FinalField.class, "must be neither static nor final");
        assertProblem(NoDefaultConstructor.class, "descriptor needs a no-argument constructor");
        assertProblem(AbstractDescriptor.class, "descriptor must be a concrete class");
    }

    private void assertProblem(Class<? extends ApproachDescriptor> type, String expectedProblem) {
        assertThatThrownBy(() -> ApproachDefinition.of(type)).isInstanceOfSatisfying(InvalidApproachException.class, e -> assertThat(e.problems()).anySatisfy(
                problem -> assertThat(problem).contains(type.getName()).contains(expectedProblem)));
    }

    abstract static class TestDescriptor implements ApproachDescriptor {
        @Override
        public ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory) {
            throw new UnsupportedOperationException();
        }
    }

    enum EmptyEnum {
    }

    static class MissingAnnotation extends TestDescriptor {
    }

    @Approach(name = "Invalid Name", description = "Invalid")
    static class InvalidApproachName extends TestDescriptor {
    }

    @Approach(name = "invalid-parameter-name", description = "Invalid")
    static class InvalidParameterName extends TestDescriptor {
        @Parameter(name = "camelCase", description = "Invalid")
        private String value = "";
    }

    @Approach(name = "unsupported-type", description = "Invalid")
    static class UnsupportedType extends TestDescriptor {
        @Parameter(name = "values", description = "Invalid")
        private Map<String, String> values = Map.of();
    }

    @Approach(name = "unsupported-list-type", description = "Invalid")
    static class UnsupportedListType extends TestDescriptor {
        @Parameter(name = "paths", description = "Invalid")
        private List<Path> paths = List.of();
    }

    @Approach(name = "raw-list-type", description = "Invalid")
    static class RawListType extends TestDescriptor {
        @SuppressWarnings("rawtypes")
        @Parameter(name = "values", description = "Invalid")
        private List values = List.of();
    }

    @Approach(name = "empty-enum", description = "Invalid")
    static class EmptyEnumParameter extends TestDescriptor {
        @Parameter(name = "value", description = "Invalid")
        private @Nullable EmptyEnum value;
    }

    @Approach(name = "two-text-inputs", description = "Invalid")
    static class TwoTextInputs extends TestDescriptor {
        @Input(InputKind.TEXT)
        private Path first;
        @Input(InputKind.TEXT)
        private Path second;
    }

    @Approach(name = "text-as-string", description = "Invalid")
    static class TextAsString extends TestDescriptor {
        @Input(InputKind.TEXT)
        private String documentation;
    }

    @Approach(name = "code-as-string", description = "Invalid")
    static class CodeAsString extends TestDescriptor {
        @Input(InputKind.CODE)
        private String code;
    }

    @Approach(name = "model-as-path", description = "Invalid")
    static class ModelAsPath extends TestDescriptor {
        @Input(InputKind.ARCHITECTURE_MODEL)
        private Path model;
    }

    @Approach(name = "primitive-int", description = "Invalid")
    static class PrimitiveInt extends TestDescriptor {
        @Parameter(name = "count", description = "Invalid")
        private int count = 1;
    }

    @Approach(name = "primitive-boolean", description = "Invalid")
    static class PrimitiveBoolean extends TestDescriptor {
        @Parameter(name = "flag", description = "Invalid")
        private boolean flag;
    }

    @Approach(name = "primitive-double", description = "Invalid")
    static class PrimitiveDouble extends TestDescriptor {
        @Parameter(name = "ratio", description = "Invalid")
        private double ratio;
    }

    @Approach(name = "duplicate-parameters", description = "Invalid")
    static class DuplicateParameters extends TestDescriptor {
        @Parameter(name = "level", description = "Invalid")
        private Integer first = 1;
        @Parameter(name = "level", description = "Invalid")
        private Integer second = 2;
    }

    @Approach(name = "parameter-shadows-input", description = "Invalid")
    static class ParameterShadowsInput extends TestDescriptor {
        @Input(InputKind.ARCHITECTURE_MODEL)
        private ArchitectureInput model;
        @Parameter(name = "model-format", description = "Invalid")
        private String format = "";
    }

    @Approach(name = "both-annotations", description = "Invalid")
    static class BothAnnotations extends TestDescriptor {
        @Input(InputKind.TEXT)
        @Parameter(name = "text", description = "Invalid")
        private Path text;
    }

    @Approach(name = "final-field", description = "Invalid")
    static class FinalField extends TestDescriptor {
        @Parameter(name = "value", description = "Invalid")
        private final String value = "";
    }

    @Approach(name = "no-default-constructor", description = "Invalid")
    static class NoDefaultConstructor extends TestDescriptor {
        NoDefaultConstructor(String unused) {
            // no no-argument constructor
        }
    }

    @Approach(name = "abstract-descriptor", description = "Invalid")
    abstract static class AbstractDescriptor extends TestDescriptor {
    }
}
