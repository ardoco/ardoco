/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.models.generators.treesitter.cpp;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.treesitter.cpp.CppExportMacroBlanker;

class CppExportMacroBlankerTest {

    @Test
    void blanksMacroBetweenClassAndName() {
        String input = "class TINYXML2_LIB XMLText {";
        // TINYXML2_LIB (12) blanked; surrounding spaces kept → 14 spaces between "class" and "XMLText"
        String expected = "class              XMLText {";
        Assertions.assertEquals(expected, CppExportMacroBlanker.blankExportMacros(input));
        Assertions.assertEquals(input.length(), CppExportMacroBlanker.blankExportMacros(input).length());
    }

    @Test
    void blanksMacroBetweenStructAndName() {
        String input = "struct EXPORT_API Foo {";
        String expected = "struct            Foo {"; // EXPORT_API -> 10 spaces; surrounding spaces kept
        Assertions.assertEquals(expected, CppExportMacroBlanker.blankExportMacros(input));
    }

    @Test
    void blanksMacroBetweenUnionAndName() {
        String input = "union DLL_API Data {";
        String expected = "union         Data {"; // DLL_API -> 7 spaces
        Assertions.assertEquals(expected, CppExportMacroBlanker.blankExportMacros(input));
    }

    @Test
    void blanksLeadingDeclarationMacroBeforeType() {
        String input = "TINYXML2_CONSTANT int X = 1;";
        String expected = "                  int X = 1;"; // 18 spaces
        Assertions.assertEquals(expected, CppExportMacroBlanker.blankExportMacros(input));
        Assertions.assertEquals(input.length(), CppExportMacroBlanker.blankExportMacros(input).length());
    }

    @Test
    void blanksLeadingMacroBeforeStaticAndStruct() {
        // EXPORT (6) blanked; following space kept → 7 spaces before static
        Assertions.assertEquals("       static int a;", CppExportMacroBlanker.blankExportMacros("EXPORT static int a;"));
        Assertions.assertEquals("     struct Node n;", CppExportMacroBlanker.blankExportMacros("ATTR struct Node n;"));
    }

    @Test
    void leavesOrdinaryClassUnchanged() {
        String input = "class Foo { int x; };";
        Assertions.assertEquals(input, CppExportMacroBlanker.blankExportMacros(input));
    }

    @Test
    void leavesAllCapsUsedAsValueUnchanged() {
        String input = "int y = MAX_SIZE * 2;";
        Assertions.assertEquals(input, CppExportMacroBlanker.blankExportMacros(input));
    }

    @Test
    void leavesMacroInsideStringUnchanged() {
        String input = "const char* s = \"class TINYXML2_LIB XMLText\";";
        Assertions.assertEquals(input, CppExportMacroBlanker.blankExportMacros(input));
    }

    @Test
    void leavesMacroInsideCommentUnchanged() {
        String line = "// class TINYXML2_LIB XMLText\nclass TINYXML2_LIB XMLText;";
        String expected = "// class TINYXML2_LIB XMLText\nclass              XMLText;";
        Assertions.assertEquals(expected, CppExportMacroBlanker.blankExportMacros(line));

        String block = "/* TINYXML2_CONSTANT int X = 1; */\nTINYXML2_CONSTANT int X = 1;";
        String expectedBlock = "/* TINYXML2_CONSTANT int X = 1; */\n                  int X = 1;";
        Assertions.assertEquals(expectedBlock, CppExportMacroBlanker.blankExportMacros(block));
    }

    @Test
    void leavesPreprocessorDefineUnchanged() {
        String input = "#define TINYXML2_CONSTANT inline constexpr\nTINYXML2_CONSTANT int X = 1;";
        String expected = "#define TINYXML2_CONSTANT inline constexpr\n                  int X = 1;";
        Assertions.assertEquals(expected, CppExportMacroBlanker.blankExportMacros(input));
    }

    @Test
    void leavesShortAllCapsUnchanged() {
        // Length < 3 must not be blanked between class and name.
        String input = "class AB Foo {";
        Assertions.assertEquals(input, CppExportMacroBlanker.blankExportMacros(input));
    }
}
