/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.PhraseNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SentenceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.WordNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.DocumentationMapper;

/**
 * Pins how {@link DocumentationMapper#convertMapToSentenceNode(Map)} turns a sentence row of the read query into a {@link SentenceNode}: words by
 * position, phrases with their words, the phrase hierarchy and the root phrases in the given order. Positions are {@code Long}, as the driver returns them.
 */
@Deterministic
class DocumentationMapperTest {

    private final DocumentationMapper mapper = new DocumentationMapper();

    @Test
    @DisplayName("Words are read with their text, lemma and POS tag and looked up by position")
    void wordsAreReadByPosition() {
        SentenceNode sentence = mapper.convertMapToSentenceNode(sentenceRow(List.of(word(3, "c"), word(1, "a"), word(2, "b")), List.of(), List.of()));

        Assertions.assertEquals(7, sentence.getSentenceNumber());
        Assertions.assertEquals("a b c", sentence.getText());
        Map<Integer, WordNode> byPosition = byPosition(sentence.getWords());
        Assertions.assertEquals(3, sentence.getWords().size());
        Assertions.assertEquals(List.of(1, 2, 3), byPosition.keySet().stream().sorted().toList());
        for (int position = 1; position <= 3; position++) {
            WordNode word = byPosition.get(position);
            String text = String.valueOf((char) ('a' + position - 1));
            Assertions.assertEquals(text, word.getText());
            Assertions.assertEquals(text + "-lemma", word.getLemma());
            Assertions.assertEquals("NN", word.getPosTag());
        }
    }

    @Test
    @DisplayName("A phrase contains the sentence's word nodes at its positions, in the given order; an unknown position is skipped")
    void phrasesContainTheirWords() {
        SentenceNode sentence = mapper.convertMapToSentenceNode(sentenceRow(List.of(word(1, "a"), word(2, "b"), word(3, "c")), List.of(phrase("p1", "b c", "NP",
                List.of(3L, 2L, 99L), List.of())), List.of("p1")));

        PhraseNode phrase = sentence.getRootPhrases().getFirst();
        Assertions.assertEquals("b c", phrase.getText());
        Assertions.assertEquals("NP", phrase.getPhraseType());
        Map<Integer, WordNode> byPosition = byPosition(sentence.getWords());
        Assertions.assertEquals(2, phrase.getContainedWords().size());
        Assertions.assertSame(byPosition.get(3), phrase.getContainedWords().get(0));
        Assertions.assertSame(byPosition.get(2), phrase.getContainedWords().get(1));
    }

    @Test
    @DisplayName("Child phrases are linked by their ids in the given order, over more than one level")
    void phraseHierarchyIsLinked() {
        SentenceNode sentence = mapper.convertMapToSentenceNode(sentenceRow(List.of(word(1, "a"), word(2, "b"), word(3, "c")), List.of(phrase("root", "a b c",
                "S", List.of(1L, 2L, 3L), List.of("np", "vp")), phrase("np", "a", "NP", List.of(1L), List.of()), phrase("vp", "b c", "VP", List.of(2L, 3L), List
                        .of("inner")), phrase("inner", "c", "NN", List.of(3L), List.of())), List.of("root")));

        Assertions.assertEquals(1, sentence.getRootPhrases().size());
        PhraseNode root = sentence.getRootPhrases().getFirst();
        Assertions.assertEquals(List.of("a", "b c"), texts(root.getChildPhrases()));
        PhraseNode verbPhrase = root.getChildPhrases().get(1);
        Assertions.assertEquals(List.of("c"), texts(verbPhrase.getChildPhrases()));
        Assertions.assertEquals(List.of(), root.getChildPhrases().getFirst().getChildPhrases());
        Assertions.assertEquals(List.of(), verbPhrase.getChildPhrases().getFirst().getChildPhrases());
    }

    @Test
    @DisplayName("A phrase without a containedWords or childIds list has no words and no children")
    void missingContainedWordsAndChildIdsAreEmpty() {
        Map<String, Object> phrase = new LinkedHashMap<>();
        phrase.put("id", "p1");
        phrase.put("text", "a");
        phrase.put("phraseType", "NP");
        SentenceNode sentence = mapper.convertMapToSentenceNode(sentenceRow(List.of(word(1, "a")), List.of(phrase), List.of("p1")));

        PhraseNode node = sentence.getRootPhrases().getFirst();
        Assertions.assertEquals(List.of(), node.getContainedWords());
        Assertions.assertEquals(List.of(), node.getChildPhrases());
    }

    @Test
    @DisplayName("A child id without a phrase in the row is skipped")
    void unknownChildIdIsSkipped() {
        SentenceNode sentence = mapper.convertMapToSentenceNode(sentenceRow(List.of(word(1, "a"), word(2, "b")), List.of(phrase("root", "a b", "S", List.of(1L,
                2L), List.of("missing", "np")), phrase("np", "a", "NP", List.of(1L), List.of())), List.of("root")));

        Assertions.assertEquals(List.of("a"), texts(sentence.getRootPhrases().getFirst().getChildPhrases()));
    }

    @Test
    @DisplayName("Root phrases follow the order of rootPhraseIds; an id without a phrase is skipped")
    void rootPhrasesKeepTheGivenOrder() {
        SentenceNode sentence = mapper.convertMapToSentenceNode(sentenceRow(List.of(word(1, "a"), word(2, "b")), List.of(phrase("first", "a", "NP", List.of(1L),
                List.of()), phrase("second", "b", "VP", List.of(2L), List.of())), List.of("second", "unknown", "first")));

        Assertions.assertEquals(List.of("b", "a"), texts(sentence.getRootPhrases()));
    }

    private static Map<String, Object> sentenceRow(List<Map<String, Object>> words, List<Map<String, Object>> phrases, List<String> rootPhraseIds) {
        return Map.of("sentenceNumber", 7L, "text", "a b c", "words", words, "phrases", phrases, "rootPhraseIds", rootPhraseIds);
    }

    private static Map<String, Object> word(long position, String text) {
        return Map.of("position", position, "text", text, "lemma", text + "-lemma", "posTag", "NN");
    }

    private static Map<String, Object> phrase(String id, String text, String type, List<Long> containedWords, List<String> childIds) {
        return Map.of("id", id, "text", text, "phraseType", type, "containedWords", containedWords, "childIds", childIds);
    }

    private static Map<Integer, WordNode> byPosition(List<WordNode> words) {
        return words.stream().collect(Collectors.toMap(WordNode::getPosition, Function.identity()));
    }

    private static List<String> texts(List<PhraseNode> phrases) {
        return phrases.stream().map(PhraseNode::getText).toList();
    }
}
