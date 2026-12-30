/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.Sentence;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jPhrase;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jSentence;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jText;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jWord;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.PhraseNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SentenceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.WordNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.DocumentationMapper;

/**
 * Phrases read back from the graph behave like the phrases of the text preprocessing: a sentence lists every phrase of its parse tree in pre-order, a
 * phrase lists every phrase below it in pre-order, and the sub- and superphrase checks hold at any depth. The tree has three levels:
 * {@code (S (NP The shop) (VP sends (NP orders)))}.
 */
@Deterministic
@SpringBootTest(classes = Neo4jPersistenceContext.class)
class PhraseTreeReadBackTest extends AbstractNeo4jTest {

    private static final String SENTENCE_TEXT = "The shop sends orders";
    private static final String S = "S The shop sends orders";
    private static final String NP_SHOP = "NP The shop";
    private static final String VP = "VP sends orders";
    private static final String NP_ORDERS = "NP orders";

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Autowired
    private Neo4jClient neo4jClient;

    @BeforeEach
    void clearDatabase() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("A graph that stores the top phrase and the direct children reads back as the whole tree")
    void readsDirectChildrenAsWholeTree() {
        GraphTree tree = new GraphTree();
        tree.sentence.setRootPhrases(new ArrayList<>(List.of(tree.s)));
        tree.s.addChildPhrase(tree.vp);
        tree.s.addChildPhrase(tree.npShop);
        tree.vp.addChildPhrase(tree.npOrders);

        assertLikeParseTree(new DocumentationMapper().mapSentenceToDomain(tree.sentence, new LinkedHashMap<>()));
    }

    @Test
    @DisplayName("A graph that stores every phrase of the sentence and every phrase below each phrase reads back as the same tree")
    void readsEveryLevelAsSameTree() {
        GraphTree tree = new GraphTree();
        tree.sentence.setRootPhrases(new ArrayList<>(List.of(tree.npOrders, tree.vp, tree.s, tree.npShop)));
        tree.s.addChildPhrase(tree.npOrders);
        tree.s.addChildPhrase(tree.vp);
        tree.s.addChildPhrase(tree.npShop);
        tree.vp.addChildPhrase(tree.npOrders);

        assertLikeParseTree(new DocumentationMapper().mapSentenceToDomain(tree.sentence, new LinkedHashMap<>()));
    }

    @Test
    @DisplayName("Phrases built with their direct children list the whole tree")
    void adaptersBuiltWithDirectChildrenListWholeTree() {
        assertLikeParseTree(createText().getSentences().get(0));
    }

    @Test
    @DisplayName("A saved phrase tree reads back as the whole tree")
    void savedTreeReadsBackAsWholeTree() {
        persistenceHandler.savePreprocessedText(createText(), "phrase_tree");

        Text loaded = persistenceHandler.loadPreprocessedText("phrase_tree");

        Assertions.assertNotNull(loaded);
        assertLikeParseTree(loaded.getSentences().get(0));
    }

    private static Text createText() {
        Neo4jSentence sentence = new Neo4jSentence(0, SENTENCE_TEXT);
        Neo4jWord the = new Neo4jWord(0, "The", "the", "DT", sentence);
        Neo4jWord shop = new Neo4jWord(1, "shop", "shop", "NN", sentence);
        Neo4jWord sends = new Neo4jWord(2, "sends", "send", "VBZ", sentence);
        Neo4jWord orders = new Neo4jWord(3, "orders", "order", "NNS", sentence);
        the.setNextWord(shop);
        shop.setPreWord(the);
        shop.setNextWord(sends);
        sends.setPreWord(shop);
        sends.setNextWord(orders);
        orders.setPreWord(sends);
        sentence.setWords(List.of(the, shop, sends, orders));

        Neo4jPhrase npOrders = new Neo4jPhrase("orders", "NP", sentence, List.of(orders), List.of());
        Neo4jPhrase vp = new Neo4jPhrase("sends orders", "VP", sentence, List.of(sends, orders), List.of(npOrders));
        Neo4jPhrase npShop = new Neo4jPhrase("The shop", "NP", sentence, List.of(the, shop), List.of());
        Neo4jPhrase s = new Neo4jPhrase(SENTENCE_TEXT, "S", sentence, List.of(the, shop, sends, orders), List.of(npShop, vp));
        sentence.setPhrases(List.of(s));
        return new Neo4jText(List.of(sentence));
    }

    private static void assertLikeParseTree(Sentence sentence) {
        List<Phrase> phrases = sentence.getPhrases().castToList();
        Assertions.assertEquals(List.of(S, NP_SHOP, VP, NP_ORDERS), describe(phrases));
        Assertions.assertEquals(List.of(3, 0, 1, 0), phrases.stream().map(p -> p.getSubphrases().size()).toList());
        Assertions.assertEquals(List.of(NP_SHOP, VP, NP_ORDERS), describe(phrases.get(0).getSubphrases().castToList()));

        List<String> subphraseOf = new ArrayList<>();
        List<String> superphraseOf = new ArrayList<>();
        for (Phrase lower : phrases) {
            for (Phrase upper : phrases) {
                if (lower.isSubphraseOf(upper)) {
                    subphraseOf.add(describe(lower) + " below " + describe(upper));
                }
                if (upper.isSuperphraseOf(lower)) {
                    superphraseOf.add(describe(lower) + " below " + describe(upper));
                }
            }
        }
        List<String> expected = List.of(NP_SHOP + " below " + S, VP + " below " + S, NP_ORDERS + " below " + S, NP_ORDERS + " below " + VP);
        Assertions.assertEquals(expected, subphraseOf);
        Assertions.assertEquals(expected, superphraseOf);

        Assertions.assertSame(phrases.get(3), phrases.get(0).getSubphrases().get(2));
        Assertions.assertSame(phrases.get(3), phrases.get(2).getSubphrases().get(0));
        Assertions.assertSame(phrases.get(3), sentence.getWords().get(3).getPhrase());
        Assertions.assertSame(phrases.get(1), sentence.getWords().get(0).getPhrase());
    }

    private static List<String> describe(List<Phrase> phrases) {
        return phrases.stream().map(PhraseTreeReadBackTest::describe).toList();
    }

    private static String describe(Phrase phrase) {
        return phrase.getPhraseType() + " " + phrase.getText();
    }

    private static final class GraphTree {
        private final SentenceNode sentence = new SentenceNode(0, SENTENCE_TEXT);
        private final List<WordNode> words = List.of(new WordNode(0, "The", "the", "DT"), new WordNode(1, "shop", "shop", "NN"), new WordNode(2, "sends",
                "send", "VBZ"), new WordNode(3, "orders", "order", "NNS"));
        private final PhraseNode s = phrase(SENTENCE_TEXT, "S", 0, 1, 2, 3);
        private final PhraseNode npShop = phrase("The shop", "NP", 0, 1);
        private final PhraseNode vp = phrase("sends orders", "VP", 2, 3);
        private final PhraseNode npOrders = phrase("orders", "NP", 3);

        private GraphTree() {
            sentence.setWords(new ArrayList<>(words));
        }

        private PhraseNode phrase(String text, String type, int... positions) {
            PhraseNode phrase = new PhraseNode(text, type);
            for (int position : positions) {
                phrase.addContainedWord(words.get(position));
            }
            return phrase;
        }
    }
}
