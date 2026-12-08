/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.nio.file.Path;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import edu.kit.kastel.mcse.ardoco.core.execution.runner.ArdocoRunner;

/**
 * Describes an approach so that it can be run from generic front ends such as the command-line interface.
 * <p>
 * Implementations are annotated with {@link Approach}, declare their inputs and parameters as fields annotated with {@link Input} and {@link Parameter}, and
 * are registered as service (e.g., with {@code @AutoService(ApproachDescriptor.class)}). They need a public no-argument constructor. A front end creates a new
 * instance per run, sets the annotated fields, calls {@link #validate()}, and, if no problems are reported, calls
 * {@link #create(String, ImmutableSortedMap, Path)}.
 */
public interface ApproachDescriptor {
    /**
     * Checks the values of the annotated fields as a whole, after a front end has set them and before it calls
     * {@link #create(String, ImmutableSortedMap, Path)}. Use it for rules that a single field cannot express, e.g., a parameter value that needs an optional
     * input, or preconditions that are cheap to check up front, e.g., credentials of an external service. Each problem is a message for the user.
     *
     * @return the problems found; empty if the values are valid
     */
    default ImmutableList<String> validate() {
        return Lists.immutable.empty();
    }

    /**
     * Creates a runner of the approach that is set up with the values of the annotated fields.
     *
     * @param projectName     the name of the project
     * @param configs         the additional configurations
     * @param outputDirectory the directory the results are written to
     * @return the runner that is set up
     */
    ArdocoRunner create(String projectName, ImmutableSortedMap<String, String> configs, Path outputDirectory);
}
