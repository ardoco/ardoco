/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.eclipse.collections.api.set.SetIterable;
import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.configuration.AbstractConfigurable;
import edu.kit.kastel.mcse.ardoco.core.execution.ConfigurationHelper;

/**
 * Reads the additional configuration of a run in the format of {@link ConfigurationHelper}: one entry {@code Class::field=value} per line. In contrast to
 * {@link ConfigurationHelper#loadAdditionalConfigs(java.io.File)}, malformed entries are errors. Blank lines are skipped.
 */
final class ConfigurationLoader {
    private static final Pattern KEY_PATTERN = Pattern.compile("[^\\s" + Pattern.quote(AbstractConfigurable.KEY_VALUE_CONNECTOR) + "]+");
    private static final String EXAMPLE = "'Class" + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "field" + AbstractConfigurable.KEY_VALUE_CONNECTOR + "value'";

    private final Supplier<? extends SetIterable<String>> configurationKeys;

    /**
     * Creates a loader.
     *
     * @param configurationKeys supplies the keys of all configurable fields, used to find unknown keys; called only if needed
     */
    ConfigurationLoader(Supplier<? extends SetIterable<String>> configurationKeys) {
        this.configurationKeys = configurationKeys;
    }

    /**
     * Loads the configuration file (if any) and applies the overrides in the given order.
     *
     * @param file      the configuration file or null
     * @param overrides entries {@code key=value} that override the file
     * @return the configuration
     * @throws InvalidInputException if the file cannot be read or an entry is malformed
     */
    ImmutableSortedMap<String, String> load(@Nullable Path file, List<String> overrides) {
        MutableSortedMap<String, String> configuration = SortedMaps.mutable.empty();
        if (file != null) {
            configuration.putAll(this.read(file).castToSortedMap());
        }
        for (String override : overrides) {
            Entry entry = parseEntry(override, "configuration entry '" + override + "'");
            configuration.put(entry.key(), entry.value());
        }
        return configuration.toImmutable();
    }

    /**
     * Reads a configuration file.
     *
     * @param file the configuration file
     * @return the configuration
     * @throws InvalidInputException if the file cannot be read or a line is malformed
     */
    ImmutableSortedMap<String, String> read(Path file) {
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new InvalidInputException("Configuration file " + file + " does not exist or is not readable");
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new InvalidInputException("Cannot read configuration file " + file + ": " + e.getMessage(), e);
        }
        return parse(lines, file.toString());
    }

    /**
     * Parses the lines of a configuration. Blank lines are skipped; a key must not occur twice.
     *
     * @param lines  the lines
     * @param source the source of the lines, used in error messages
     * @return the configuration
     * @throws InvalidInputException if a line is malformed or a key occurs twice
     */
    ImmutableSortedMap<String, String> parse(List<String> lines, String source) {
        MutableSortedMap<String, String> configuration = SortedMaps.mutable.empty();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            String location = source + ":" + (i + 1);
            Entry entry = parseEntry(line, location);
            if (configuration.containsKey(entry.key())) {
                throw new InvalidInputException(location + ": duplicate configuration key '" + entry.key() + "'");
            }
            configuration.put(entry.key(), entry.value());
        }
        return configuration.toImmutable();
    }

    /**
     * Returns the keys of the given configuration that do not belong to any configurable field. Such keys may be misspelled.
     *
     * @param configuration the configuration
     * @return the unknown keys, sorted
     */
    ImmutableList<String> unknownKeys(ImmutableSortedMap<String, String> configuration) {
        if (configuration.isEmpty()) {
            return Lists.immutable.empty();
        }
        SetIterable<String> knownKeys = this.configurationKeys.get();
        return configuration.keysView().reject(knownKeys::contains).toSortedList().toImmutable();
    }

    /**
     * Formats a configuration, one entry {@code key=value} per line, so that {@link #parse(List, String)} reads it back unchanged.
     *
     * @param configuration the configuration
     * @return the lines, sorted by key
     */
    static ImmutableList<String> format(ImmutableSortedMap<String, String> configuration) {
        return configuration.keyValuesView().collect(pair -> pair.getOne() + AbstractConfigurable.KEY_VALUE_CONNECTOR + pair.getTwo()).toList().toImmutable();
    }

    private static Entry parseEntry(String text, String location) {
        String[] parts = text.split(Pattern.quote(AbstractConfigurable.KEY_VALUE_CONNECTOR), 2);
        if (parts.length != 2 || !KEY_PATTERN.matcher(parts[0]).matches()) {
            throw new InvalidInputException(location + ": malformed configuration entry '" + text + "', expected " + EXAMPLE);
        }
        return new Entry(parts[0], parts[1]);
    }

    private record Entry(String key, String value) {
    }
}
