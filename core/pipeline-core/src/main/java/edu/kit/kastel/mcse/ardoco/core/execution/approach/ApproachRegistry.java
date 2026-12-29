/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.execution.approach;

import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;

/**
 * The registry of all available approaches. Descriptors are discovered with {@link ServiceLoader} and validated when the registry is created; their classes
 * are read without creating service instances. Use {@link ApproachDefinition#newInstance()} to get a fresh descriptor instance per run.
 */
public final class ApproachRegistry {
    private final ImmutableList<ApproachDefinition> approaches;

    private ApproachRegistry(ImmutableList<ApproachDefinition> approaches) {
        this.approaches = approaches;
    }

    /**
     * Loads all {@link ApproachDescriptor} services visible to the context class loader.
     *
     * @return the registry
     * @throws InvalidApproachException if a descriptor is declared incorrectly or two approaches share a name
     */
    public static ApproachRegistry load() {
        return fromServiceLoader(ServiceLoader.load(ApproachDescriptor.class));
    }

    /**
     * Loads all {@link ApproachDescriptor} services visible to the given class loader.
     *
     * @param classLoader the class loader to search
     * @return the registry
     * @throws InvalidApproachException if a descriptor is declared incorrectly or two approaches share a name
     */
    public static ApproachRegistry load(ClassLoader classLoader) {
        return fromServiceLoader(ServiceLoader.load(ApproachDescriptor.class, classLoader));
    }

    /**
     * Creates a registry of the given descriptor classes, without service discovery.
     *
     * @param types the descriptor classes
     * @return the registry
     * @throws InvalidApproachException if a descriptor is declared incorrectly or two approaches share a name
     */
    public static ApproachRegistry of(Iterable<Class<? extends ApproachDescriptor>> types) {
        MutableList<String> problems = Lists.mutable.empty();
        MutableList<ApproachDefinition> definitions = Lists.mutable.empty();
        for (Class<? extends ApproachDescriptor> type : types) {
            try {
                definitions.add(ApproachDefinition.of(type));
            } catch (InvalidApproachException e) {
                problems.addAll(e.problems().castToList());
            }
        }
        definitions.groupBy(ApproachDefinition::name)
                .keyMultiValuePairsView()
                .select(pair -> pair.getTwo().size() > 1)
                .collect(pair -> "duplicate approach name '" + pair.getOne() + "': " + pair.getTwo().collect(d -> d.type().getName()).toSortedList())
                .toSortedList()
                .into(problems);
        if (!problems.isEmpty()) {
            throw new InvalidApproachException(problems.toImmutable());
        }
        return new ApproachRegistry(definitions.toSortedListBy(ApproachDefinition::name).toImmutable());
    }

    private static ApproachRegistry fromServiceLoader(ServiceLoader<ApproachDescriptor> serviceLoader) {
        ImmutableList<Class<? extends ApproachDescriptor>> types;
        try {
            types = Lists.immutable.fromStream(serviceLoader.stream().map(ServiceLoader.Provider::type));
        } catch (ServiceConfigurationError e) {
            throw new InvalidApproachException(Lists.immutable.of("cannot load approach descriptors: " + e.getMessage()));
        }
        return of(types);
    }

    /**
     * Returns all approaches, sorted by name.
     *
     * @return all approaches
     */
    public ImmutableList<ApproachDefinition> approaches() {
        return this.approaches;
    }

    /**
     * Returns the names of all approaches, sorted.
     *
     * @return the names of all approaches
     */
    public ImmutableList<String> names() {
        return this.approaches.collect(ApproachDefinition::name);
    }

    /**
     * Returns the approach with the given name.
     *
     * @param name the name of the approach
     * @return the approach or empty
     */
    public Optional<ApproachDefinition> find(String name) {
        return Optional.ofNullable(this.approaches.detect(approach -> approach.name().equals(name)));
    }
}
