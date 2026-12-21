/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;

import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.PhraseType;
import edu.kit.kastel.mcse.ardoco.core.api.text.Word;

/**
 * Adapter class for Phrase entities stored in Neo4j. This class implements the Phrase interface and provides methods to access the properties of a phrase.
 * Instances are built from the graph for inspection and are never serialized.
 */
public class Neo4jPhrase implements Phrase {

    private final String text;
    private final PhraseType phraseType;
    private final Neo4jSentence parentSentence;
    @SuppressWarnings("java:S1948") // the adapter is built from the graph for inspection and never serialized
    private final ImmutableList<Word> containedWords;
    @SuppressWarnings("java:S1948") // the adapter is built from the graph for inspection and never serialized
    private final ImmutableList<Phrase> subPhrases;

    /**
     * Creates a phrase. The phrases below it may be given as its direct children or as all phrases below it; either way {@link #getSubphrases()}
     * returns every phrase below it once, in pre-order, as the parse tree of the text preprocessing does.
     *
     * @param text           the text of the phrase
     * @param phraseTypeStr  the phrase type, such as NP
     * @param parentSentence the sentence of the phrase
     * @param containedWords the words of the phrase in text order
     * @param subPhrases     the phrases below this phrase, in pre-order
     */
    public Neo4jPhrase(String text, String phraseTypeStr, Neo4jSentence parentSentence, List<Neo4jWord> containedWords, List<Phrase> subPhrases) {
        this.text = text;
        this.phraseType = PhraseType.get(phraseTypeStr);
        this.parentSentence = parentSentence;
        this.containedWords = Lists.immutable.withAll(containedWords);
        this.subPhrases = withPhrasesBelow(subPhrases);
    }

    /**
     * Lists the given phrases and every phrase below them, each once, in pre-order: a phrase comes before the phrases below it, and the phrases below it
     * come before the next given phrase that is not below it. The given phrases must be in pre-order themselves, as direct children or as all phrases
     * below a phrase.
     *
     * @param phrases the phrases, in pre-order
     * @return the phrases and every phrase below them, each once
     */
    static ImmutableList<Phrase> withPhrasesBelow(List<? extends Phrase> phrases) {
        MutableList<Phrase> result = Lists.mutable.empty();
        for (Phrase phrase : phrases) {
            if (result.contains(phrase)) {
                continue;
            }
            result.add(phrase);
            for (Phrase below : phrase.getSubphrases()) {
                if (!result.contains(below)) {
                    result.add(below);
                }
            }
        }
        return result.toImmutable();
    }

    @Override
    public int getSentenceNumber() {
        return parentSentence.getSentenceNumber();
    }

    @Override
    public String getText() {
        return text;
    }

    @Override
    public PhraseType getPhraseType() {
        return phraseType;
    }

    @Override
    public ImmutableList<Word> getContainedWords() {
        return containedWords;
    }

    @Override
    public ImmutableList<Phrase> getSubphrases() {
        return subPhrases;
    }

    // Between two phrases read from the graph the stored tree decides at any depth, as the parse tree does for the phrases of the text preprocessing: a
    // phrase that covers the same words as its parent (ROOT above S) is still below it. Word containment is the fallback for other phrases.
    @Override
    public boolean isSuperphraseOf(Phrase other) {
        if (other instanceof Neo4jPhrase) {
            return this.subPhrases.contains(other);
        }
        return this.getContainedWords().containsAll((Collection<?>) other.getContainedWords()) && this.getContainedWords().size() > other.getContainedWords()
                .size();
    }

    @Override
    public boolean isSubphraseOf(Phrase other) {
        if (other instanceof Neo4jPhrase otherPhrase) {
            return otherPhrase.subPhrases.contains(this);
        }
        return other.getContainedWords().containsAll((Collection<?>) this.getContainedWords()) && other.getContainedWords().size() > this.getContainedWords()
                .size();
    }

    @Override
    public ImmutableSortedMap<Word, Integer> getPhraseVector() {
        var map = SortedMaps.mutable.<Word, Integer>empty();
        var grouped = getContainedWords().groupBy(Word::getText);
        grouped.keysView().toSortedList().forEach(wordText -> {
            var words = grouped.get(wordText);
            map.put(words.getAny(), words.size());
        });
        return map.toImmutable();
    }

    @Override
    public int compareTo(Phrase o) {
        if (this == o) {
            return 0;
        }
        // Same order as PhraseImpl (CoreNLP); the start position keeps repeated phrases of one sentence apart.
        return Comparator.comparing(Phrase::getSentenceNumber)
                .thenComparing(Phrase::getText)
                .thenComparing(Phrase::getPhraseType)
                .thenComparingInt(Neo4jPhrase::startPosition)
                .compare(this, o);
    }

    private static int startPosition(Phrase phrase) {
        var words = phrase.getContainedWords();
        return words.isEmpty() ? -1 : words.get(0).getPosition();
    }
}
