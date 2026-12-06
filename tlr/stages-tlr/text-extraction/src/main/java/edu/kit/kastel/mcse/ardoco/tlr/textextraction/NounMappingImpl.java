/* Licensed under MIT 2021-2026. */
package edu.kit.kastel.mcse.ardoco.tlr.textextraction;

import static edu.kit.kastel.mcse.ardoco.core.common.AggregationFunctions.AVERAGE;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.factory.SortedSets;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.api.map.sorted.ImmutableSortedMap;
import org.eclipse.collections.api.map.sorted.MutableSortedMap;
import org.eclipse.collections.api.set.sorted.ImmutableSortedSet;
import org.eclipse.collections.api.set.sorted.MutableSortedSet;
import org.jspecify.annotations.Nullable;

import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.MappingKind;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.Word;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.architecture.NoHashCodeEquals;
import edu.kit.kastel.mcse.ardoco.core.common.AggregationFunctions;
import edu.kit.kastel.mcse.ardoco.core.data.Confidence;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;

/**
 * The Class NounMapping is a basic realization of {@link NounMapping}.
 *
 * <p>{@code ardocoId} is a UUID, so knowledge-graph upserts stay unique within a run.
 * In-process merges still keep the earliest mapping's id via {@link #ardocoIdOfEarliest}.
 * {@link #CREATION_TIME_COUNTER} is only for in-run merge ordering, not graph identity.
 */
@Deterministic
@NoHashCodeEquals
public class NounMappingImpl implements NounMapping {

    protected static final AtomicLong CREATION_TIME_COUNTER = new AtomicLong(0);

    @Serial
    private static final long serialVersionUID = -5128471930482617301L;

    private static final AggregationFunctions DEFAULT_AGGREGATOR = AVERAGE;
    private final String ardocoId;
    private final Long earliestCreationTime;
    private final MutableSortedSet<Word> words;
    private @Nullable MutableSortedSet<Phrase> phrases;
    private final MutableSortedMap<MappingKind, Confidence> distribution;
    private final MutableList<Word> referenceWords;
    private final MutableList<String> surfaceForms;
    private final String reference;
    private boolean isDefinedAsCompound;

    /**
     * Instantiates a new noun mapping. A new creation time and ardoco id will be generated.
     *
     * @param words          the list of words for this nounmapping
     * @param kind           the kind of mapping
     * @param claimant       the claimant that created this mapping
     * @param probability    the confidence
     * @param referenceWords the reference words
     * @param surfaceForms   the surface forms
     */
    public NounMappingImpl(ImmutableSortedSet<Word> words, MappingKind kind, Claimant claimant, double probability, ImmutableList<Word> referenceWords,
            ImmutableList<String> surfaceForms) {
        this(newArdocoId(), CREATION_TIME_COUNTER.incrementAndGet(), words, kind, claimant, probability, referenceWords, surfaceForms);
    }

    /**
     * Constructor. A new creation time and ardoco id will be generated.
     *
     * @param words          the words
     * @param distribution   the distribution map (kind to confidence)
     * @param referenceWords the reference words
     * @param surfaceForms   the surface forms
     * @param reference      the String reference
     */
    public NounMappingImpl(ImmutableSortedSet<Word> words, ImmutableSortedMap<MappingKind, Confidence> distribution, ImmutableList<Word> referenceWords,
            ImmutableList<String> surfaceForms, String reference) {
        this(newArdocoId(), CREATION_TIME_COUNTER.incrementAndGet(), words, distribution, referenceWords, surfaceForms, reference);
    }

    /**
     * Constructor used when identity should be preserved (e.g. after a merge).
     *
     * @param ardocoId             stable id to keep across merges
     * @param earliestCreationTime the earliest creation time
     * @param words                the words
     * @param distribution         the distribution map (kind to confidence)
     * @param referenceWords       the reference words
     * @param surfaceForms         the surface forms
     * @param reference            the String reference
     */
    public NounMappingImpl(String ardocoId, Long earliestCreationTime, ImmutableSortedSet<Word> words, ImmutableSortedMap<MappingKind, Confidence> distribution,
            ImmutableList<Word> referenceWords, ImmutableList<String> surfaceForms, String reference) {
        this.ardocoId = Objects.requireNonNull(ardocoId);
        this.earliestCreationTime = earliestCreationTime;
        this.words = words.toSortedSet();
        this.distribution = distribution.toSortedMap();
        this.referenceWords = referenceWords.toList();
        this.surfaceForms = surfaceForms.toList();
        this.reference = reference;
        this.isDefinedAsCompound = false;
    }

    /**
     * Constructor that keeps a given creation time but assigns a fresh ardoco id.
     *
     * @param earliestCreationTime the earliest creation time
     * @param words                the words
     * @param distribution         the distribution map (kind to confidence)
     * @param referenceWords       the reference words
     * @param surfaceForms         the surface forms
     * @param reference            the String reference
     */
    public NounMappingImpl(Long earliestCreationTime, ImmutableSortedSet<Word> words, ImmutableSortedMap<MappingKind, Confidence> distribution,
            ImmutableList<Word> referenceWords, ImmutableList<String> surfaceForms, String reference) {
        this(newArdocoId(), earliestCreationTime, words, distribution, referenceWords, surfaceForms, reference);
    }

    /**
     * Instantiates a new noun mapping with a given creation time and a fresh ardoco id.
     *
     * @param earliestCreationTime the earliest creation time
     * @param words                the list of words for this nounmapping
     * @param kind                 the kind of mapping
     * @param claimant             the claimant that created this mapping
     * @param probability          the confidence
     * @param referenceWords       the reference words
     * @param surfaceForms         the surface forms
     */
    public NounMappingImpl(Long earliestCreationTime, ImmutableSortedSet<Word> words, MappingKind kind, Claimant claimant, double probability,
            ImmutableList<Word> referenceWords, ImmutableList<String> surfaceForms) {
        this(newArdocoId(), earliestCreationTime, words, kind, claimant, probability, referenceWords, surfaceForms);
    }

    private NounMappingImpl(String ardocoId, Long earliestCreationTime, ImmutableSortedSet<Word> words, MappingKind kind, Claimant claimant, double probability,
            ImmutableList<Word> referenceWords, ImmutableList<String> surfaceForms) {
        this(ardocoId, earliestCreationTime, words.toSortedSet().toImmutable(), SortedMaps.immutable.empty(), referenceWords, surfaceForms, calculateReference(
                referenceWords));

        Objects.requireNonNull(claimant);
        this.distribution.putIfAbsent(MappingKind.NAME, new Confidence(DEFAULT_AGGREGATOR));
        this.distribution.putIfAbsent(MappingKind.TYPE, new Confidence(DEFAULT_AGGREGATOR));
        this.addKindWithProbability(kind, claimant, probability);
    }

    @Override
    public String getArdocoId() {
        return this.ardocoId;
    }

    @Override
    public final ImmutableSortedSet<Word> getWords() {
        return this.words.toImmutable();
    }

    @Override
    public String getReference() {
        return this.reference;
    }

    private static String calculateReference(ImmutableList<Word> words) {
        return words.collect(Word::getText).makeString(" ");
    }

    @Override
    public final ImmutableList<Word> getReferenceWords() {
        return this.referenceWords.toImmutable();
    }

    @Override
    public final ImmutableList<Integer> getMappingSentenceNo() {
        MutableList<Integer> positions = Lists.mutable.empty();
        for (Word word : this.words) {
            positions.add(word.getSentenceNumber() + 1);
        }
        return positions.toSortedList().toImmutable();
    }

    @Override
    public ImmutableSortedSet<Phrase> getPhrases() {
        var currentPhrases = this.phrases;
        if (currentPhrases == null) {
            currentPhrases = SortedSets.mutable.empty();
            for (Word word : this.words) {
                if (currentPhrases.contains(word.getPhrase())) {
                    continue;
                }
                currentPhrases.add(word.getPhrase());
            }
            this.phrases = currentPhrases;
        }
        return currentPhrases.toImmutable();
    }

    @Override
    public void addKindWithProbability(MappingKind kind, Claimant claimant, double probability) {
        var currentProbability = this.getConfidence(kind);
        Objects.requireNonNull(claimant);
        currentProbability.addAgentConfidence(claimant, probability);
    }

    @Override
    public ImmutableSortedMap<MappingKind, Confidence> getDistribution() {
        return this.distribution.toImmutable();
    }

    @Override
    public double getProbability() {
        return this.getConfidence(this.getKind()).getConfidence();
    }

    private Confidence getConfidence(MappingKind kind) {
        return Objects.requireNonNull(this.distribution.get(kind), "No confidence for mapping kind " + kind);
    }

    @Override
    public MappingKind getKind() {
        var probName = this.getConfidence(MappingKind.NAME).getConfidence();
        var probType = this.getConfidence(MappingKind.TYPE).getConfidence();
        if (probName >= probType) {
            return MappingKind.NAME;
        }
        return MappingKind.TYPE;
    }

    @Override
    public boolean isCompound() {
        return this.isDefinedAsCompound;
    }

    @Override
    public String toString() {
        return "NounMapping [" + "ardocoId=" + this.ardocoId + //
                ", distribution=" + this.distribution.keyValuesView().collect(entry -> entry.getOne() + ":" + entry.getTwo()).makeString(",") + //
                ", reference=" + this.getReference() + //
                ", node=" + String.join(", ", this.surfaceForms) + //
                ", position=" + String.join(", ", this.getWords().collect(word -> String.valueOf(word.getPosition()))) + //
                ", probability=" + this.getProbability() + ", isCompound=" + this.isCompound() + "]";
    }

    @Override
    public double getProbabilityForKind(MappingKind mappingKind) {
        return this.getConfidence(mappingKind).getConfidence();
    }

    @Override
    public ImmutableList<String> getSurfaceForms() {
        return this.surfaceForms.toImmutable();
    }

    public static Long earliestCreationTime(NounMapping... nounMappings) {
        Long earliest = Long.MAX_VALUE;
        for (var mapping : nounMappings) {
            if (mapping instanceof NounMappingImpl impl && impl.earliestCreationTime() < earliest) {
                earliest = impl.earliestCreationTime();
            }
        }
        if (earliest == Long.MAX_VALUE) {
            throw new IllegalArgumentException("None of the noun mappings has a creation time");
        }
        return earliest;
    }

    /**
     * Returns the ardoco id of the mapping with the earliest creation time.
     * Used so merges keep a stable knowledge-graph identity.
     *
     * @param nounMappings the noun mappings to choose from
     * @return the ardoco id of the earliest mapping, or a fresh id if none of the mappings is a {@code NounMappingImpl}
     */
    public static String ardocoIdOfEarliest(NounMapping... nounMappings) {
        NounMappingImpl earliest = null;
        for (var mapping : nounMappings) {
            if (mapping instanceof NounMappingImpl impl && (earliest == null || impl.earliestCreationTime() < earliest.earliestCreationTime())) {
                earliest = impl;
            }
        }
        if (earliest == null) {
            return newArdocoId();
        }
        return earliest.getArdocoId();
    }

    /**
     * Fresh id; a UUID, unlike {@code IdentifierProvider}'s process-local counter, cannot collide with ids from other id sources.
     */
    private static String newArdocoId() {
        return UUID.randomUUID().toString();
    }

    public Long earliestCreationTime() {
        return this.earliestCreationTime;
    }

    /**
     * Advances the in-process creation-time counter (e.g. when stored mappings are mapped back to the domain).
     *
     * @return the next creation time
     */
    public static long nextEarliestCreationTime() {
        return CREATION_TIME_COUNTER.incrementAndGet();
    }

    public ImmutableSortedSet<Word> words() {
        return this.words.toImmutable();
    }

    public void setIsDefinedAsCompound(boolean isDefinedAsCompound) {
        this.isDefinedAsCompound = isDefinedAsCompound;
    }
}
