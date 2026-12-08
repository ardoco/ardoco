/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp;

import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;

/**
 * Blanks common C/C++ export / attribute macros that sit in positions tree-sitter cannot
 * parse as part of a normal declaration, while preserving source length (spaces only) so
 * byte offsets and line numbers stay identical.
 * <p>
 * Two positions are rewritten outside of strings and comments:
 * <ul>
 * <li>between {@code class}/{@code struct}/{@code union} and the type name
 * ({@code class TINYXML2_LIB XMLText} → blank {@code TINYXML2_LIB});</li>
 * <li>at the start of a declaration before a type or storage keyword
 * ({@code TINYXML2_CONSTANT int X = 1;} → blank {@code TINYXML2_CONSTANT}).</li>
 * </ul>
 * Candidates are ALL_CAPS identifiers of length ≥ 3 matching {@code [A-Z][A-Z0-9_]*}.
 */
@Deterministic
public final class CppExportMacroBlanker {

    private static final Set<String> DECLARATION_FOLLOWERS = declarationFollowers();

    private static Set<String> declarationFollowers() {
        Set<String> followers = new LinkedHashSet<>();
        followers.add("int");
        followers.add("void");
        followers.add("bool");
        followers.add("char");
        followers.add("const");
        followers.add("static");
        followers.add("inline");
        followers.add("unsigned");
        followers.add("long");
        followers.add("double");
        followers.add("float");
        followers.add("size_t");
        followers.add("struct");
        followers.add("class");
        return followers;
    }

    private CppExportMacroBlanker() {
    }

    /**
     * Returns {@code source} unchanged if nothing matched, otherwise a same-length copy with
     * matching macros replaced by spaces.
     */
    public static String blankExportMacros(String source) {
        if (source == null || source.isEmpty()) {
            return source;
        }
        char[] chars = source.toCharArray();
        boolean changed = blankInPlace(chars);
        return changed ? new String(chars) : source;
    }

    private static boolean blankInPlace(char[] chars) {
        boolean changed = false;
        int i = 0;
        boolean lineStart = true;
        boolean declarationStart = true;
        while (i < chars.length) {
            char c = chars[i];
            if (c == '/' && i + 1 < chars.length && chars[i + 1] == '/') {
                i = skipLineComment(chars, i);
                lineStart = true;
                declarationStart = true;
                continue;
            }
            if (c == '/' && i + 1 < chars.length && chars[i + 1] == '*') {
                i = skipBlockComment(chars, i);
                continue;
            }
            if (c == '"') {
                i = skipString(chars, i, '"');
                declarationStart = false;
                lineStart = false;
                continue;
            }
            if (c == '\'') {
                i = skipString(chars, i, '\'');
                declarationStart = false;
                lineStart = false;
                continue;
            }
            if (c == '#') {
                i = skipToEndOfLine(chars, i);
                lineStart = true;
                declarationStart = true;
                continue;
            }
            if (c == '\n' || c == '\r') {
                i++;
                lineStart = true;
                declarationStart = true;
                continue;
            }
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == ';' || c == '{' || c == '}') {
                i++;
                declarationStart = true;
                lineStart = false;
                continue;
            }

            int classBlank = tryBlankClassStructUnionMacro(chars, i);
            if (classBlank >= 0) {
                if (classBlank > 0) {
                    changed = true;
                }
                i = skipIdentifier(chars, i);
                declarationStart = false;
                lineStart = false;
                continue;
            }

            if ((declarationStart || lineStart) && tryBlankDeclarationLeadingMacro(chars, i)) {
                changed = true;
                i = skipIdentifier(chars, i);
                declarationStart = false;
                lineStart = false;
                continue;
            }

            if (isIdentStart(c)) {
                i = skipIdentifier(chars, i);
            } else {
                i++;
            }
            declarationStart = false;
            lineStart = false;
        }
        return changed;
    }

    /**
     * @return -1 if not class/struct/union; 0 if keyword matched but nothing blanked; 1 if blanked
     */
    private static int tryBlankClassStructUnionMacro(char[] chars, int i) {
        String keyword = matchKeyword(chars, i, "class", "struct", "union");
        if (keyword == null) {
            return -1;
        }
        int afterKeyword = i + keyword.length();
        int macroStart = skipWhitespace(chars, afterKeyword);
        if (macroStart >= chars.length || !isAllCapsIdentStart(chars[macroStart])) {
            return 0;
        }
        int macroEnd = skipIdentifier(chars, macroStart);
        if (macroEnd - macroStart < 3 || !isAllCapsIdent(chars, macroStart, macroEnd)) {
            return 0;
        }
        int afterMacroWs = skipWhitespace(chars, macroEnd);
        if (afterMacroWs >= chars.length || !isIdentStart(chars[afterMacroWs])) {
            return 0;
        }
        blankRange(chars, macroStart, macroEnd);
        return 1;
    }

    private static boolean tryBlankDeclarationLeadingMacro(char[] chars, int i) {
        if (!isAllCapsIdentStart(chars[i])) {
            return false;
        }
        int macroEnd = skipIdentifier(chars, i);
        if (macroEnd - i < 3 || !isAllCapsIdent(chars, i, macroEnd)) {
            return false;
        }
        int afterWs = skipWhitespace(chars, macroEnd);
        if (afterWs >= chars.length || !isIdentStart(chars[afterWs])) {
            return false;
        }
        int followerEnd = skipIdentifier(chars, afterWs);
        String follower = new String(chars, afterWs, followerEnd - afterWs);
        if (!DECLARATION_FOLLOWERS.contains(follower)) {
            return false;
        }
        blankRange(chars, i, macroEnd);
        return true;
    }

    private static @Nullable String matchKeyword(char[] chars, int i, String... keywords) {
        for (String keyword : keywords) {
            if (regionMatchesKeyword(chars, i, keyword)) {
                return keyword;
            }
        }
        return null;
    }

    private static boolean regionMatchesKeyword(char[] chars, int i, String keyword) {
        int n = keyword.length();
        if (i + n > chars.length) {
            return false;
        }
        for (int k = 0; k < n; k++) {
            if (chars[i + k] != keyword.charAt(k)) {
                return false;
            }
        }
        return i + n >= chars.length || !isIdentPart(chars[i + n]);
    }

    private static void blankRange(char[] chars, int start, int end) {
        for (int i = start; i < end; i++) {
            chars[i] = ' ';
        }
    }

    private static int skipWhitespace(char[] chars, int i) {
        while (i < chars.length && Character.isWhitespace(chars[i]) && chars[i] != '\n' && chars[i] != '\r') {
            i++;
        }
        return i;
    }

    private static int skipIdentifier(char[] chars, int i) {
        if (i >= chars.length || !isIdentStart(chars[i])) {
            return i;
        }
        i++;
        while (i < chars.length && isIdentPart(chars[i])) {
            i++;
        }
        return i;
    }

    private static int skipLineComment(char[] chars, int i) {
        i += 2;
        while (i < chars.length && chars[i] != '\n' && chars[i] != '\r') {
            i++;
        }
        return i;
    }

    private static int skipBlockComment(char[] chars, int i) {
        i += 2;
        while (i + 1 < chars.length && !(chars[i] == '*' && chars[i + 1] == '/')) {
            i++;
        }
        return Math.min(chars.length, i + 2);
    }

    private static int skipString(char[] chars, int i, char quote) {
        i++;
        while (i < chars.length) {
            char c = chars[i];
            if (c == '\\' && i + 1 < chars.length) {
                i += 2;
                continue;
            }
            if (c == quote) {
                return i + 1;
            }
            if (c == '\n' || c == '\r') {
                return i;
            }
            i++;
        }
        return i;
    }

    private static int skipToEndOfLine(char[] chars, int i) {
        while (i < chars.length && chars[i] != '\n' && chars[i] != '\r') {
            i++;
        }
        return i;
    }

    private static boolean isIdentStart(char c) {
        return c == '_' || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
    }

    private static boolean isIdentPart(char c) {
        return isIdentStart(c) || (c >= '0' && c <= '9');
    }

    private static boolean isAllCapsIdentStart(char c) {
        return c >= 'A' && c <= 'Z';
    }

    private static boolean isAllCapsIdent(char[] chars, int start, int end) {
        for (int i = start; i < end; i++) {
            char c = chars[i];
            if (!((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_')) {
                return false;
            }
        }
        return true;
    }
}
