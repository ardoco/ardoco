/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SentenceNode;

/**
 * The id of a sentence node keeps the sentence number and the hash code of the text apart, so that two sentences cannot get the same id because the
 * digits of one number and hash code read like those of the other.
 */
class SentenceNodeIdTest {

    @Test
    @DisplayName("Two sentences whose number and text hash code have the same digits in a row have different ids")
    void numberAndHashCodeAreSeparated() {
        String textWithHashCode25 = "\u0019";
        String textWithHashCode5 = "\u0005";
        Assertions.assertEquals(25, textWithHashCode25.hashCode());
        Assertions.assertEquals(5, textWithHashCode5.hashCode());

        SentenceNode sentence1 = new SentenceNode(1, textWithHashCode25);
        SentenceNode sentence12 = new SentenceNode(12, textWithHashCode5);

        Assertions.assertNotEquals(sentence1.getArdocoId(), sentence12.getArdocoId());
        Assertions.assertEquals("1:25", sentence1.getArdocoId());
        Assertions.assertEquals("12:5", sentence12.getArdocoId());
    }
}
