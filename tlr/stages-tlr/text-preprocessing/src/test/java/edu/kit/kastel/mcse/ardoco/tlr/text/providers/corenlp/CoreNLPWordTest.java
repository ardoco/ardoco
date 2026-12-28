/* Licensed under MIT 2022-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.text.providers.corenlp;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.text.NlpInformant;
import edu.kit.kastel.mcse.ardoco.tlr.text.providers.base.WordTest;

class CoreNLPWordTest extends WordTest {
    @Override
    protected NlpInformant getProvider() {
        return CoreNLPProviderTest.getCoreNLPProvider();
    }

    @Test
    void getPreWordOfSecondWordTest() {
        var words = getProvider().getAnnotatedText().words();
        Assertions.assertEquals(words.get(0), words.get(1).getPreWord());
    }

    @Test
    void getPreWordOfFirstWordTest() {
        var words = getProvider().getAnnotatedText().words();
        Assertions.assertNull(words.get(0).getPreWord());
    }

    @Test
    void getNextWordOfLastWordTest() {
        var words = getProvider().getAnnotatedText().words();
        Assertions.assertNull(words.get(words.size() - 1).getNextWord());
    }
}
