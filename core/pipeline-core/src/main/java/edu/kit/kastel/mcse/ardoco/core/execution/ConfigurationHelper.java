/* Licensed under MIT 2022-2026. */
package edu.kit.kastel.mcse.ardoco.core.execution;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.stream.Collectors;

import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.factory.SortedSets;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.eclipse.collections.api.set.sorted.ImmutableSortedSet;
import org.eclipse.collections.api.set.sorted.MutableSortedSet;
import org.reflections.Reflections;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.configuration.AbstractConfigurable;
import edu.kit.kastel.mcse.ardoco.core.configuration.ChildClassConfigurable;
import edu.kit.kastel.mcse.ardoco.core.configuration.Configurable;
import edu.kit.kastel.mcse.ardoco.core.configuration.ConfigurationInstantiatorUtils;
import edu.kit.kastel.mcse.ardoco.core.configuration.NoDefaultConfiguration;

@Deterministic
public class ConfigurationHelper {
    private static final Logger logger = LoggerFactory.getLogger(ConfigurationHelper.class);
    private static final String ARDOCO_PACKAGE = "edu.kit.kastel.mcse.ardoco";

    private ConfigurationHelper() throws IllegalAccessException {
        throw new IllegalAccessException();
    }

    /**
     * Loads a file containing additional configurations and returns a map of configuration options.
     *
     * @param additionalConfigsFile the file containing the additional configurations
     * @return a map with the additional configurations
     */
    public static ImmutableSortedMap<String, String> loadAdditionalConfigs(File additionalConfigsFile) {
        MutableSortedMap<String, String> additionalConfigs = SortedMaps.mutable.empty();
        if (additionalConfigsFile != null && (!additionalConfigsFile.exists() || !additionalConfigsFile.isFile())) {
            throw new IllegalArgumentException("File " + additionalConfigsFile.getAbsolutePath() + " is not a valid configuration file!");
        }
        if (additionalConfigsFile == null) {
            return additionalConfigs.toImmutable();
        }

        try (var scanner = new Scanner(additionalConfigsFile, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                var line = scanner.nextLine();
                if (line == null || line.isBlank()) {
                    continue;
                }
                var values = line.split(AbstractConfigurable.KEY_VALUE_CONNECTOR, 2);
                if (values.length != 2) {
                    logger.error(
                            "Found config line \"{}\". Layout has to be: 'KEY" + AbstractConfigurable.KEY_VALUE_CONNECTOR + "VALUE', e.g., 'SimpleClassName" + AbstractConfigurable.CLASS_ATTRIBUTE_CONNECTOR + "AttributeName" + AbstractConfigurable.KEY_VALUE_CONNECTOR + "42",
                            line);
                } else {
                    additionalConfigs.put(values[0], values[1]);
                }
            }
        } catch (IOException e) {
            logger.error(e.getMessage(), e);
        }
        return additionalConfigs.toImmutable();
    }

    /**
     * Returns a map containing all default configuration options for all configurable classes in the ARDoCo framework.
     *
     * @return a map with all default configuration options
     */
    public static ImmutableSortedMap<String, String> getDefaultConfigurationOptions() {
        MutableSortedMap<String, String> configs = SortedMaps.mutable.empty();
        var reflectAccess = new Reflections(ARDOCO_PACKAGE);
        var classesThatMayBeConfigured = reflectAccess.getSubTypesOf(AbstractConfigurable.class)
                .stream()
                .filter(c -> c.getPackageName().startsWith(ARDOCO_PACKAGE))
                .filter(c -> !Modifier.isAbstract(c.getModifiers()))
                .filter(c -> !c.getPackageName().contains("tests"))
                .filter(c -> !c.isAnnotationPresent(NoDefaultConfiguration.class))
                .filter(ConfigurationHelper::hasConfigurableFields)
                .toList();
        for (var clazz : classesThatMayBeConfigured) {
            try {
                processConfigurationOfClass(configs, clazz);
            } catch (InvocationTargetException | InstantiationException | IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        return configs.toImmutable();
    }

    /**
     * Returns the keys of all configurable fields of all configurable classes in the ARDoCo framework. In contrast to
     * {@link #getDefaultConfigurationOptions()}, this includes the plain fields of abstract classes and of classes without default configuration. Fields
     * marked as {@link ChildClassConfigurable} are keyed by the class of the configured object, so only concrete classes have keys for them.
     *
     * @return the keys of all configurable fields, sorted
     */
    public static ImmutableSortedSet<String> getConfigurationKeys() {
        MutableSortedSet<String> keys = SortedSets.mutable.empty();
        var reflectAccess = new Reflections(ARDOCO_PACKAGE);
        var configurableClasses = reflectAccess.getSubTypesOf(AbstractConfigurable.class)
                .stream()
                .filter(c -> c.getPackageName().startsWith(ARDOCO_PACKAGE))
                .toList();
        for (var clazz : configurableClasses) {
            List<Field> fields = new ArrayList<>();
            findImportantFields(clazz, fields);
            boolean isAbstract = Modifier.isAbstract(clazz.getModifiers());
            for (Field field : fields) {
                if (isAbstract && field.isAnnotationPresent(ChildClassConfigurable.class)) {
                    continue;
                }
                keys.add(AbstractConfigurable.getKeyOfField(clazz, field.getDeclaringClass(), field));
            }
        }
        return keys.toImmutable();
    }

    private static boolean hasConfigurableFields(Class<?> clazz) {
        List<Field> fields = new ArrayList<>();
        findImportantFields(clazz, fields);
        return !fields.isEmpty();
    }

    /**
     * Processes the configuration of a specific class by creating an instance and extracting all configurable fields.
     *
     * @param configs the map to store configuration options in
     * @param clazz   the class to process
     * @throws InvocationTargetException if the constructor cannot be invoked
     * @throws InstantiationException    if the class cannot be instantiated
     * @throws IllegalAccessException    if access to fields is denied
     */
    protected static void processConfigurationOfClass(MutableSortedMap<String, String> configs, Class<? extends AbstractConfigurable> clazz)
            throws InvocationTargetException, InstantiationException, IllegalAccessException {
        var object = ConfigurationInstantiatorUtils.createObject(clazz);
        List<Field> fields = new ArrayList<>();
        findImportantFields(object.getClass(), fields);
        fillConfigs(object, fields, configs);
    }

    private static void fillConfigs(AbstractConfigurable object, List<Field> fields, MutableSortedMap<String, String> configs) throws IllegalAccessException {
        for (Field f : fields) {
            f.setAccessible(true);
            var key = AbstractConfigurable.getKeyOfField(object, f.getDeclaringClass(), f);
            var rawValue = f.get(object);
            var value = getValue(rawValue);
            if (configs.containsKey(key)) {
                throw new IllegalArgumentException("Found duplicate entry in map: " + key);
            }
            configs.put(key, value);
        }
    }

    private static String getValue(Object rawValue) {
        if (rawValue instanceof String s) {
            return s;
        }
        if (rawValue instanceof Integer i) {
            return Integer.toString(i);
        }
        if (rawValue instanceof Double d) {
            return String.format(Locale.ENGLISH, "%f", d);
        }
        if (rawValue instanceof Boolean b) {
            return String.valueOf(b);
        }
        if (rawValue instanceof List<?> s && s.stream().allMatch(String.class::isInstance)) {
            return s.stream().map(Object::toString).collect(Collectors.joining(AbstractConfigurable.LIST_SEPARATOR));
        }
        if (rawValue instanceof Enum<?> e) {
            return e.name();
        }

        throw new IllegalArgumentException("RawValue has no type that may be transformed to an Configuration" + rawValue + "[" + rawValue.getClass() + "]");

    }

    private static void findImportantFields(Class<?> clazz, List<Field> fields) {
        if (clazz == Object.class || clazz == AbstractConfigurable.class) {
            return;
        }

        for (var field : clazz.getDeclaredFields()) {
            if (field.isAnnotationPresent(Configurable.class)) {
                fields.add(field);
            }
        }
        findImportantFields(clazz.getSuperclass(), fields);
    }
}
