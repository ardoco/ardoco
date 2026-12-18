/* Licensed under MIT 2023-2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import edu.kit.kastel.mcse.ardoco.core.api.text.DependencyTag;
import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.Sentence;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.api.text.Word;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherRows;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jPhrase;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jSentence;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jText;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jWord;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.DependencyRelationship;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.PhraseNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SentenceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.TextNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.WordNode;

/**
 * Converts the preprocessed documentation text of ArDoCo into its graph nodes (the text node with its sentences, words and phrases) for saving, and graph
 * nodes or query rows back into the text and its sentences when loading.
 */
@Deterministic
@Component
public class DocumentationMapper {

    private static final Logger logger = LoggerFactory.getLogger(DocumentationMapper.class);

    public TextNode toNode(Text domainText, String documentId) {
        TextNode textNode = new TextNode(documentId);
        int estimatedWordCount = domainText.getSentences().size() * 25;
        Map<Integer, WordNode> wordIndexMap = LinkedHashMap.newLinkedHashMap(estimatedWordCount);
        Map<Phrase, PhraseNode> phraseCache = LinkedHashMap.newLinkedHashMap(estimatedWordCount / 2);

        SentenceNode prevSentenceNode = null;

        for (Sentence domainSentence : domainText.getSentences()) {
            SentenceNode sentenceNode = new SentenceNode(domainSentence.getSentenceNumber(), domainSentence.getText());
            textNode.addSentence(sentenceNode);

            if (prevSentenceNode != null) {
                prevSentenceNode.setNextSentence(sentenceNode);
            }

            List<WordNode> sentenceWords = new ArrayList<>(domainSentence.getWords().size());
            WordNode prevWordNode = null;
            for (Word domainWord : domainSentence.getWords()) {
                WordNode wordNode = new WordNode(domainWord.getPosition(), domainWord.getText(), domainWord.getLemma(), domainWord.getPosTag().toString());

                sentenceWords.add(wordNode);
                wordIndexMap.put(domainWord.getPosition(), wordNode);

                if (prevWordNode != null) {
                    prevWordNode.setNextWord(wordNode);
                }
                prevWordNode = wordNode;
            }
            sentenceNode.setWords(sentenceWords);

            for (Phrase domainPhrase : domainSentence.getPhrases()) {
                sentenceNode.getRootPhrases().add(mapPhraseToNode(domainPhrase, wordIndexMap, phraseCache));
            }

            prevSentenceNode = sentenceNode;
        }

        createNodeDependencies(domainText, wordIndexMap);
        return textNode;
    }

    public Text toDomain(TextNode textNode) {
        logger.debug("Mapping TextNode (ID: {}) to Domain Model.", textNode.getArdocoId());
        Map<Integer, Neo4jWord> globalWordMap = new LinkedHashMap<>();

        var sentenceNodes = new ArrayList<>(textNode.getSentences());
        sentenceNodes.sort(Comparator.comparingInt(SentenceNode::getSentenceNumber));

        List<Neo4jSentence> sentences = new ArrayList<>();
        for (SentenceNode sNode : sentenceNodes) {
            sentences.add(mapSentenceToDomain(sNode, globalWordMap));
        }

        createDomainDependencies(textNode, globalWordMap);

        return new Neo4jText(sentences);
    }

    public SentenceNode convertMapToSentenceNode(Map<String, Object> data) {
        String sentenceContext = "sentence row";
        int sentenceNumber = CypherRows.required(data, "sentenceNumber", Number.class, sentenceContext).intValue();
        SentenceNode sNode = new SentenceNode(sentenceNumber, CypherRows.required(data, "text", String.class, sentenceContext));

        String wordContext = "word of sentence " + sentenceNumber;
        List<Map<String, Object>> wordsData = CypherRows.required(data, "words", List.class, sentenceContext);
        Map<Integer, WordNode> wordLookup = readWords(wordsData, wordContext);
        sNode.setWords(new ArrayList<>(wordLookup.values()));

        List<String> rootPhraseIds = CypherRows.required(data, "rootPhraseIds", List.class, sentenceContext);
        List<Map<String, Object>> phrasesData = CypherRows.required(data, "phrases", List.class, sentenceContext);
        String phraseContext = "phrase of sentence " + sentenceNumber;

        Map<String, PhraseNode> phraseLookup = new LinkedHashMap<>();
        Map<String, List<String>> hierarchyMap = new LinkedHashMap<>();
        readPhrases(phrasesData, phraseContext, wordLookup, phraseLookup, hierarchyMap);
        linkPhraseHierarchy(phraseLookup, hierarchyMap);

        List<PhraseNode> rootPhrases = rootPhraseIds.stream().map(phraseLookup::get).filter(java.util.Objects::nonNull).toList();

        sNode.setRootPhrases(new ArrayList<>(rootPhrases));
        return sNode;
    }

    private static Map<Integer, WordNode> readWords(List<Map<String, Object>> wordsData, String wordContext) {
        Map<Integer, WordNode> wordLookup = new LinkedHashMap<>();
        for (Map<String, Object> w : wordsData) {
            WordNode wn = new WordNode(CypherRows.required(w, "position", Number.class, wordContext).intValue(), CypherRows.required(w, "text", String.class,
                    wordContext), CypherRows.required(w, "lemma", String.class, wordContext), CypherRows.required(w, "posTag", String.class, wordContext));
            wordLookup.put(wn.getPosition(), wn);
        }
        return wordLookup;
    }

    private static void readPhrases(List<Map<String, Object>> phrasesData, String phraseContext, Map<Integer, WordNode> wordLookup,
            Map<String, PhraseNode> phraseLookup, Map<String, List<String>> hierarchyMap) {
        for (Map<String, Object> pMap : phrasesData) {
            String id = (String) pMap.get("id");
            PhraseNode pNode = new PhraseNode(CypherRows.required(pMap, "text", String.class, phraseContext), CypherRows.required(pMap, "phraseType",
                    String.class, phraseContext));

            // Link Words to this specific Phrase
            List<Object> wordPos = (List<Object>) pMap.get("containedWords");
            if (wordPos != null) {
                for (Object pos : wordPos) {
                    WordNode wn = wordLookup.get(((Number) pos).intValue());
                    if (wn != null) {
                        pNode.addContainedWord(wn);
                    }
                }
            }
            phraseLookup.put(id, pNode);
            hierarchyMap.put(id, (List<String>) pMap.get("childIds"));
        }
    }

    private static void linkPhraseHierarchy(Map<String, PhraseNode> phraseLookup, Map<String, List<String>> hierarchyMap) {
        for (Map.Entry<String, PhraseNode> entry : phraseLookup.entrySet()) {
            PhraseNode parentNode = entry.getValue();
            List<String> childrenIds = hierarchyMap.get(entry.getKey());

            if (childrenIds != null) {
                for (String childId : childrenIds) {
                    PhraseNode childNode = phraseLookup.get(childId);
                    if (childNode != null) {
                        parentNode.addChildPhrase(childNode);
                    }
                }
            }
        }
    }

    public Neo4jSentence mapSentenceToDomain(SentenceNode sNode, Map<Integer, Neo4jWord> globalWordMap) {
        Neo4jSentence sentence = new Neo4jSentence(sNode.getSentenceNumber(), sNode.getText());

        var wordNodes = new ArrayList<>(sNode.getWords());
        wordNodes.sort(Comparator.comparingInt(WordNode::getPosition));

        List<Neo4jWord> words = new ArrayList<>();
        Map<Integer, Neo4jWord> sentenceWordMap = new LinkedHashMap<>(); // Local map for phrase resolution

        for (WordNode wNode : wordNodes) {
            Neo4jWord word = new Neo4jWord(wNode.getPosition(), wNode.getText(), wNode.getLemma(), wNode.getPosTag(), sentence);
            words.add(word);
            sentenceWordMap.put(wNode.getPosition(), word);
            globalWordMap.put(wNode.getPosition(), word);
        }

        // Link Words (Pre/Next)
        for (int i = 0; i < words.size(); i++) {
            Neo4jWord current = words.get(i);
            if (i > 0) {
                current.setPreWord(words.get(i - 1));
            }
            if (i < words.size() - 1) {
                current.setNextWord(words.get(i + 1));
            }
        }

        List<Phrase> phrases = new ArrayList<>();
        for (PhraseNode pNode : sortedByConstituencyPreOrder(sNode.getRootPhrases())) {
            phrases.add(mapPhraseToDomain(pNode, sentence, sentenceWordMap));
        }

        sentence.setWords(words);
        sentence.setPhrases(phrases);

        return sentence;
    }

    private Neo4jPhrase mapPhraseToDomain(PhraseNode pNode, Neo4jSentence parentSentence, Map<Integer, Neo4jWord> wordMap) {
        List<Phrase> childPhrases = new ArrayList<>();
        for (PhraseNode childNode : sortedByConstituencyPreOrder(pNode.getChildPhrases())) {
            childPhrases.add(mapPhraseToDomain(childNode, parentSentence, wordMap));
        }

        List<WordNode> sortedWords = new ArrayList<>(pNode.getContainedWords());
        sortedWords.sort(Comparator.comparingInt(WordNode::getPosition));
        List<Neo4jWord> containedWords = sortedWords.stream().map(wn -> wordMap.get(wn.getPosition())).toList();

        return new Neo4jPhrase(pNode.getText(), pNode.getPhraseType(), parentSentence, containedWords, childPhrases);
    }

    // Neo4j returns CONTAINS_WORD/HAS_CHILD_PHRASE relationships in no defined order, so words are sorted by
    // position and child phrases by (first position asc, word count desc, descendant count desc) - the
    // constituency pre-order; code relying on getContainedWords().get(0) as "the phrase's start" needs this.
    private static List<PhraseNode> sortedByConstituencyPreOrder(List<PhraseNode> phrases) {
        List<PhraseNode> sorted = new ArrayList<>(phrases);
        sorted.sort(Comparator.comparingInt(DocumentationMapper::firstWordPosition)
                .thenComparing(Comparator.comparingInt((PhraseNode p) -> p.getContainedWords().size()).reversed())
                .thenComparing(Comparator.comparingInt((PhraseNode p) -> p.getChildPhrases().size()).reversed()));
        return sorted;
    }

    private static int firstWordPosition(PhraseNode phrase) {
        return phrase.getContainedWords().stream().mapToInt(WordNode::getPosition).min().orElse(Integer.MAX_VALUE);
    }

    private void createDomainDependencies(TextNode textNode, Map<Integer, Neo4jWord> globalWordMap) {
        for (SentenceNode sNode : textNode.getSentences()) {
            for (WordNode wNode : sNode.getWords()) {
                Neo4jWord source = globalWordMap.get(wNode.getPosition());
                if (source != null) {
                    addDependencies(source, wNode.getDependencies(), globalWordMap);
                }
            }
        }
    }

    private static void addDependencies(Neo4jWord source, @Nullable List<DependencyRelationship> deps, Map<Integer, Neo4jWord> globalWordMap) {
        if (deps == null) {
            return;
        }
        for (DependencyRelationship rel : deps) {
            WordNode targetNode = rel.getTargetWord();
            if (targetNode == null) {
                continue;
            }
            Neo4jWord target = globalWordMap.get(targetNode.getPosition());
            DependencyTag tag = parseDependencyTag(rel.getDependencyType());
            if (tag != null && target != null) {
                source.addOutgoingDependency(tag, target);
                target.addIncomingDependency(tag, source);
            }
        }
    }

    private static @Nullable DependencyTag parseDependencyTag(String dependencyType) {
        try {
            return DependencyTag.valueOf(dependencyType);
        } catch (IllegalArgumentException e) {
            logger.warn("Unknown Dependency Tag: {}", dependencyType);
            return null;
        }
    }

    private void createNodeDependencies(Text domainText, Map<Integer, WordNode> wordMap) {
        for (Word word : domainText.words()) {
            WordNode sourceNode = wordMap.get(word.getPosition());
            if (sourceNode == null) {
                continue;
            }

            for (DependencyTag tag : DependencyTag.values()) {
                for (Word target : word.getOutgoingDependencyWordsWithType(tag)) {
                    WordNode targetNode = wordMap.get(target.getPosition());
                    if (targetNode != null) {
                        sourceNode.addDependency(tag.name(), targetNode);
                    }
                }
            }
        }
    }

    private PhraseNode mapPhraseToNode(Phrase domainPhrase, Map<Integer, WordNode> wordMap, Map<Phrase, PhraseNode> phraseCache) {
        if (phraseCache.containsKey(domainPhrase)) {
            return phraseCache.get(domainPhrase);
        }

        PhraseNode phraseNode = new PhraseNode(domainPhrase.getText(), domainPhrase.getPhraseType().toString());
        phraseCache.put(domainPhrase, phraseNode);

        for (Word containedWord : domainPhrase.getContainedWords()) {
            if (wordMap.containsKey(containedWord.getPosition())) {
                phraseNode.addContainedWord(wordMap.get(containedWord.getPosition()));
            }
        }

        for (Phrase subPhrase : domainPhrase.getSubphrases()) {
            if (subPhrase == domainPhrase) {
                continue;
            }
            PhraseNode childNode = mapPhraseToNode(subPhrase, wordMap, phraseCache);
            phraseNode.addChildPhrase(childNode);
        }

        return phraseNode;
    }

}
