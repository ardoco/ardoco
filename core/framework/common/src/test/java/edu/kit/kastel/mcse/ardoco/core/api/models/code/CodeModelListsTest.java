/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.api.models.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.SortedMap;

import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel.CodeModelDto;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;

/**
 * Checks that the id lists of datatypes and the content of modules are empty, never {@code null}, after reading a code model whose JSON omits them or sets
 * them to {@code null}, as older code model files do.
 */
class CodeModelListsTest {

    private static final String MISSING_AND_NULL_LISTS = """
            {"id":"model","codeItemRepository":{"repository":{
            "p":{"type":"CodePackage","id":"p","name":"pkg","parentId":null},
            "q":{"type":"CodePackage","id":"q","name":"other","parentId":null,"content":null},
            "c":{"type":"ClassUnit","id":"c","name":"Missing","content":[]},
            "i":{"type":"InterfaceUnit","id":"i","name":"Null","extendedDataTypesIds":null,"implementedDataTypesIds":null,"datatypeReferencesIds":null,"content":[]}
            }},"content":["p","q"],"codeFiles":[]}
            """;

    private static final String EMPTY_LISTS = """
            {"id":"model","codeItemRepository":{"repository":{
            "p":{"type":"CodePackage","id":"p","name":"pkg","parentId":null,"content":[]},
            "q":{"type":"CodePackage","id":"q","name":"other","parentId":null,"content":[]},
            "c":{"type":"ClassUnit","id":"c","name":"Missing","extendedDataTypesIds":[],"implementedDataTypesIds":[],"datatypeReferencesIds":[],"content":[]},
            "i":{"type":"InterfaceUnit","id":"i","name":"Null","extendedDataTypesIds":[],"implementedDataTypesIds":[],"datatypeReferencesIds":[],"content":[]}
            }},"content":["p","q"],"codeFiles":[]}
            """;

    private static final String MISSING_AND_NULL_DATATYPE_CONTENT = """
            {"id":"model","codeItemRepository":{"repository":{
            "c":{"type":"ClassUnit","id":"c","name":"Missing"},
            "i":{"type":"InterfaceUnit","id":"i","name":"Null","content":null}
            }},"content":["c","i"],"codeFiles":[]}
            """;

    private static SortedMap<String, CodeItem> read(String json) {
        CodeModelDto dto = JsonHandling.createObjectMapper().readValue(json, CodeModelDto.class);
        return dto.codeItemRepository().getRepository();
    }

    @Test
    void missingOrNullDatatypeListsAreReadAsEmptyLists() {
        SortedMap<String, CodeItem> items = read(MISSING_AND_NULL_LISTS);
        for (String id : List.of("c", "i")) {
            Datatype datatype = (Datatype) items.get(id);
            assertEquals(List.of(), datatype.getExtendedDataTypesIds(), id);
            assertEquals(List.of(), datatype.getImplementedDataTypesIds(), id);
            assertEquals(List.of(), datatype.getDatatypeReferencesIds(), id);
            assertTrue(datatype.getExtendedTypes().isEmpty(), id);
            assertTrue(datatype.getImplementedTypes().isEmpty(), id);
            assertTrue(datatype.getDatatypeReferences().isEmpty(), id);
        }
    }

    @Test
    void missingOrNullModuleContentIsReadAsEmptyList() {
        SortedMap<String, CodeItem> items = read(MISSING_AND_NULL_LISTS);
        for (String id : List.of("p", "q")) {
            CodeModule module = (CodeModule) items.get(id);
            assertEquals(List.of(), module.getRawContentIds(), id);
            assertTrue(module.getContent().isEmpty(), id);
        }
    }

    @Test
    void missingOrNullDatatypeContentIsReadAsEmptyList() {
        SortedMap<String, CodeItem> items = read(MISSING_AND_NULL_DATATYPE_CONTENT);
        for (String id : List.of("c", "i")) {
            Datatype datatype = (Datatype) items.get(id);
            assertEquals(List.of(), datatype.getContentIds(), id);
            assertTrue(datatype.getContent().isEmpty(), id);
        }
    }

    @Test
    void modelWithMissingOrNullListsEqualsModelWithEmptyLists() {
        SortedMap<String, CodeItem> missingAndNull = read(MISSING_AND_NULL_LISTS);
        SortedMap<String, CodeItem> empty = read(EMPTY_LISTS);
        assertEquals(empty, missingAndNull);
        for (String id : empty.keySet()) {
            assertEquals(empty.get(id).hashCode(), missingAndNull.get(id).hashCode(), id);
        }
    }
}
