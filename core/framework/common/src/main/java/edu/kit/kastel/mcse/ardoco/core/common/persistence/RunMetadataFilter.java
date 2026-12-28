/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import java.util.List;
import java.util.Locale;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

/**
 * Drops secret-like keys from a run configuration by their field name and masks user info in uri values before the configuration is stored.
 */
public final class RunMetadataFilter {

    private static final List<String> SECRET_FIELD_NAME_SUBSTRINGS = List.of("password", "secret", "token", "credential", "apikey");

    private static final String SECRET_FIELD_NAME_SUFFIX = "key";

    private static final String FIELD_SEPARATOR = "::";

    /**
     * Scheme, then the user info up to the last {@code @} before the path, query or fragment, so that an {@code @} in the password is masked as
     * well, then the rest of the uri.
     */
    private static final Pattern URI_USER_INFO = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.-]*://)[^/?#]*@(.*)$");

    private RunMetadataFilter() {
    }

    public static boolean isSecretLikeKey(String key) {
        int separator = key.lastIndexOf(FIELD_SEPARATOR);
        String fieldName = (separator < 0 ? key : key.substring(separator + FIELD_SEPARATOR.length())).toLowerCase(Locale.ROOT);
        return fieldName.endsWith(SECRET_FIELD_NAME_SUFFIX) || SECRET_FIELD_NAME_SUBSTRINGS.stream().anyMatch(fieldName::contains);
    }

    public static String maskUserInfo(String value) {
        var matcher = URI_USER_INFO.matcher(value);
        if (!matcher.matches()) {
            return value;
        }
        return matcher.group(1) + "***@" + matcher.group(2);
    }

    public static SortedMap<String, String> filterSecrets(ImmutableSortedMap<String, String> configuration, List<String> droppedKeysOut) {
        SortedMap<String, String> result = new TreeMap<>();
        for (var entry : configuration.keyValuesView()) {
            String key = entry.getOne();
            if (isSecretLikeKey(key)) {
                droppedKeysOut.add(key);
                continue;
            }
            result.put(key, maskUserInfo(entry.getTwo()));
        }
        return result;
    }
}
