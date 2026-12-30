/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models;

import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import tools.jackson.databind.JsonNode;

/**
 * Turns models into the JSON trees of ArDoCo's own serialization, so that a test can compare an original model with a model read back from the graph
 * field by field. The trees use the same mapper and the same data transfer objects that write a code model file, so every field main serializes is
 * compared, also fields that are added to the model classes later.
 */
public final class ModelJson {

    private ModelJson() {
        throw new IllegalAccessError("Utility class");
    }

    /**
     * {@return the JSON tree of the code model's data transfer object: id, every code item with all its fields, the content list and the code files}
     *
     * @param model the code model
     */
    public static JsonNode codeModelTree(CodeModel model) {
        return JsonHandling.createObjectMapper().valueToTree(model.createCodeModelDto());
    }

    /**
     * {@return the JSON tree of the architecture model's data transfer object: id, every item with its fields and the content list in order}
     *
     * @param model the architecture model
     */
    public static JsonNode architectureModelTree(ArchitectureModel model) {
        return JsonHandling.createObjectMapper().valueToTree(model.createArchitectureModelDto());
    }

    /**
     * Finds the first place where two JSON trees differ. A model tree can have tens of thousands of items, so a test reports this place instead of both
     * whole trees.
     *
     * @param expected the expected tree
     * @param actual   the actual tree
     * @return {@code null} if the trees are equal, otherwise the path of the first difference with both values there
     */
    public static @Nullable String firstDifference(JsonNode expected, JsonNode actual) {
        return firstDifference("$", expected, actual);
    }

    private static @Nullable String firstDifference(String path, @Nullable JsonNode expected, @Nullable JsonNode actual) {
        if (expected == null || actual == null) {
            return expected == actual ? null : path + ": expected " + expected + " but was " + actual;
        }
        if (expected.isObject() && actual.isObject()) {
            for (String name : expected.propertyNames()) {
                String difference = firstDifference(path + "." + name, expected.get(name), actual.get(name));
                if (difference != null) {
                    return difference;
                }
            }
            for (String name : actual.propertyNames()) {
                if (!expected.has(name)) {
                    return path + "." + name + ": not expected but was " + actual.get(name);
                }
            }
            return null;
        }
        if (expected.isArray() && actual.isArray()) {
            for (int i = 0; i < Math.min(expected.size(), actual.size()); i++) {
                String difference = firstDifference(path + "[" + i + "]", expected.get(i), actual.get(i));
                if (difference != null) {
                    return difference;
                }
            }
            return expected.size() == actual.size() ? null : path + ": expected " + expected.size() + " elements but was " + actual.size();
        }
        return expected.equals(actual) ? null : path + ": expected " + expected + " but was " + actual;
    }
}
