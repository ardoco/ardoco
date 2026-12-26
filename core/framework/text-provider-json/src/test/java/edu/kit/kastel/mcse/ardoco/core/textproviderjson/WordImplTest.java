/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.textproviderjson;

import org.eclipse.collections.api.list.ImmutableList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.text.Word;
import edu.kit.kastel.mcse.ardoco.core.textproviderjson.converter.DtoToObjectConverter;

class WordImplTest {
    private static final DtoToObjectConverter CONVERTER = new DtoToObjectConverter();
    private ImmutableList<Word> words;

    @BeforeEach
    void init() throws Exception {
        words = CONVERTER.convertText(TestUtil.generateDefaultDTO()).words();
    }

    @Test
    void getPreWordOfSecondWordTest() {
        Assertions.assertEquals(words.get(0), words.get(1).getPreWord());
    }

    @Test
    void getPreWordOfFirstWordTest() {
        Assertions.assertNull(words.get(0).getPreWord());
    }

    @Test
    void getNextWordOfLastWordTest() {
        Assertions.assertNull(words.get(words.size() - 1).getNextWord());
    }
}
