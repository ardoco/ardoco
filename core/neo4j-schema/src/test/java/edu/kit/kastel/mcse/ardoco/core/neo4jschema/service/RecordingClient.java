/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;

/**
 * A {@link Neo4jClient} that records every statement with the values bound to its parameters and answers {@code all()} with the rows of the given
 * function. Every call of the fluent API returns a proxy of the interface the method declares, except {@code to(...)}, which returns the spec on
 * which {@code bind(...)} was called, and {@code bindAll(...)}, which returns the spec it was called on.
 */
@Deterministic
final class RecordingClient implements InvocationHandler {

    final List<Statement> statements = new ArrayList<>();
    private final Function<Statement, List<Map<String, Object>>> rows;
    private final Map<Class<?>, Object> proxies = new LinkedHashMap<>();
    private Object pendingValue = "";
    private @Nullable Object bindOwner;

    RecordingClient(Function<Statement, List<Map<String, Object>>> rows) {
        this.rows = rows;
    }

    Neo4jClient client() {
        return (Neo4jClient) proxyOf(Neo4jClient.class);
    }

    /**
     * Returns the elements of the list bound to {@code parameter} in every recorded statement whose text contains {@code cypherPart}, in the order in
     * which they were sent.
     */
    List<Object> boundElements(String cypherPart, String parameter) {
        List<Object> elements = new ArrayList<>();
        for (Statement statement : statements) {
            if (statement.cypher().contains(cypherPart)) {
                elements.addAll((List<?>) Objects.requireNonNull(statement.parameters().get(parameter)));
            }
        }
        return elements;
    }

    /**
     * Returns the value of {@code key} in every row of the list bound to {@code parameter} in every recorded statement whose text contains
     * {@code cypherPart}, in the order in which the rows were sent.
     */
    List<Object> boundRowValues(String cypherPart, String parameter, String key) {
        return boundElements(cypherPart, parameter).stream().map(row -> Objects.requireNonNull(((Map<?, ?>) row).get(key))).toList();
    }

    private Object proxyOf(Class<?> type) {
        return proxies.computeIfAbsent(type, key -> Proxy.newProxyInstance(Neo4jClient.class.getClassLoader(), new Class<?>[] { key }, this));
    }

    @Override
    public Object invoke(Object self, Method method, Object[] args) {
        return switch (method.getName()) {
            case "toString" -> "RecordingClient";
            case "hashCode" -> System.identityHashCode(self);
            case "equals" -> self == args[0];
            case "query" -> {
                statements.add(new Statement((String) args[0], new LinkedHashMap<>()));
                yield answerByReturnType(method);
            }
            case "bind" -> {
                pendingValue = Objects.requireNonNull(args[0]);
                bindOwner = self;
                yield answerByReturnType(method);
            }
            case "to" -> {
                statements.getLast().parameters().put((String) args[0], pendingValue);
                yield Objects.requireNonNull(bindOwner);
            }
            case "bindAll" -> {
                new TreeMap<>((Map<?, ?>) args[0]).forEach((name, value) -> statements.getLast().parameters().put((String) name, value));
                yield self;
            }
            default -> answerByReturnType(method);
        };
    }

    private Object answerByReturnType(Method method) {
        Class<?> type = method.getReturnType();
        if (Collection.class.isAssignableFrom(type)) {
            return rows.apply(statements.getLast());
        }
        if (type == Optional.class) {
            return Optional.empty();
        }
        if (type.isInterface()) {
            return proxyOf(type);
        }
        return null;
    }

    /**
     * A sent statement with the values bound to its parameters, in binding order. The parameters of one {@code bindAll(...)} call are recorded in the
     * order of their names, because the map passed to it may have no order of its own.
     */
    @Deterministic
    record Statement(String cypher, Map<String, Object> parameters) {
    }
}
