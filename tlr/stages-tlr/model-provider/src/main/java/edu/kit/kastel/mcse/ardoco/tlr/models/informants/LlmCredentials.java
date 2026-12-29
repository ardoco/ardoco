/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.informants;

import java.util.Objects;
import java.util.function.UnaryOperator;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;

/**
 * Checks up front that the environment variables the chosen LLMs need are set (see {@link LargeLanguageModel#requiredEnvironmentVariables()}), so that a
 * descriptor can report missing credentials in {@code ApproachDescriptor#validate()} instead of failing
 * while the runner is set up or run.
 */
public final class LlmCredentials {
    /**
     * The environment the LLMs read their credentials from: a {@code .env} file in the working directory first, then the environment variables. Variables
     * that are not set are blank.
     */
    public static final UnaryOperator<String> ENVIRONMENT = variable -> Objects.requireNonNullElse(Environment.getEnv(variable), "");

    private LlmCredentials() {
        throw new IllegalAccessError();
    }

    /**
     * Returns a problem for each environment variable that one of the LLMs needs but that is not set or blank.
     *
     * @param environment the environment, e.g., {@link #ENVIRONMENT}
     * @param llms        the LLMs that will be used
     * @return the problems, one per missing variable; empty if all variables are set
     */
    public static ImmutableList<String> check(UnaryOperator<String> environment, LargeLanguageModel... llms) {
        ImmutableList<LargeLanguageModel> distinctLlms = Lists.immutable.of(llms).distinct();
        return distinctLlms.flatCollect(LargeLanguageModel::requiredEnvironmentVariables)
                .distinct()
                .reject(variable -> isSet(environment.apply(variable)))
                .collect(variable -> missing(variable, distinctLlms.select(llm -> llm.requiredEnvironmentVariables().contains(variable))));
    }

    /**
     * Returns a problem for each of the environment variables that is not set or blank.
     *
     * @param environment the environment, e.g., {@link #ENVIRONMENT}
     * @param variables   the names of the variables that are needed
     * @param user        what needs the variables, e.g., "ArTEMiS embeddings"
     * @return the problems, one per missing variable; empty if all variables are set
     */
    public static ImmutableList<String> checkVariables(UnaryOperator<String> environment, ImmutableList<String> variables, String user) {
        return variables.reject(variable -> isSet(environment.apply(variable))).collect(variable -> missing(variable, user + " need it"));
    }

    private static String missing(String variable, String needs) {
        return "Environment variable " + variable + " is not set; " + needs + " (set it in the environment or in a .env file in the working directory)";
    }

    private static String missing(String variable, ImmutableList<LargeLanguageModel> users) {
        String needs = users.size() == 1 ? "the LLM " + users.getOnly() + " needs it" : "the LLMs " + users.makeString(", ") + " need it";
        return missing(variable, needs);
    }

    private static boolean isSet(@Nullable String value) {
        // Environments given by callers (e.g., maps) may return null for unset variables
        return value != null && !value.isBlank();
    }
}
