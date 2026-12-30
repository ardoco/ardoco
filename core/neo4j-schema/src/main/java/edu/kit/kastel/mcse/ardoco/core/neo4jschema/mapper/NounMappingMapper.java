/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.MappingKind;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.Word;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherBatches;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.textextraction.NounMappingNode;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;

/**
 * Maps a domain {@link NounMapping} to the properties and link targets of a Neo4j {@link NounMappingNode}.
 * Words/phrases are linked to existing documentation nodes (never recreated).
 */
@Deterministic
@Component
public class NounMappingMapper {

    /** Claimant used only when restoring confidences from stored probability doubles. */
    public static final Claimant RESTORE_CLAIMANT = new Claimant() {
    };

    private static final String PHRASE_LOOKUP_QUERY = """
            UNWIND $phrases AS phrase
            MATCH (w:Word {position: phrase.positions[0]}) USING INDEX SEEK w:Word(position)
            MATCH (p:Phrase {phraseType: phrase.type})-[:CONTAINS_WORD]->(w)
            MATCH (p)-[:CONTAINS_WORD]->(contained:Word)
            WITH phrase, p, collect(DISTINCT contained.position) AS phrasePositions
            WHERE size(phrasePositions) = size(phrase.positions) AND ALL(position IN phrase.positions WHERE position IN phrasePositions)
            WITH phrase, collect(p.id) AS phraseIds
            RETURN phrase.key AS key, phraseIds[0] AS phraseId
            """;

    private final Neo4jClient neo4jClient;

    public NounMappingMapper(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    /**
     * Scalar properties of the NounMapping node, for {@code NounMappingRepository#saveWithLinks} and {@code NounMappingRepository#saveAllWithLinks}.
     * <p>
     * The keys must equal the field names of {@link NounMappingNode}: Spring Data maps those fields 1:1 (no {@code @Property} overrides), so a
     * node read through {@code NounMappingRepository} carries these values.
     *
     * @param mapping the domain noun mapping
     * @return property map (mutable, may contain {@code null} values)
     */
    public Map<String, Object> toProperties(NounMapping mapping) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("reference", mapping.getReference());
        props.put("kind", mapping.getKind().name());
        props.put("probability", mapping.getProbability());
        props.put("isCompound", mapping.isCompound());
        props.put("surfaceForms", new ArrayList<>(mapping.getSurfaceForms().toList()));
        props.put("nameProbability", mapping.getProbabilityForKind(MappingKind.NAME));
        props.put("typeProbability", mapping.getProbabilityForKind(MappingKind.TYPE));
        return props;
    }

    /**
     * Distinct word positions in iteration order.
     *
     * @param words the words
     * @return their distinct positions
     */
    public static List<Integer> positionsOf(Iterable<? extends Word> words) {
        Set<Integer> positions = new LinkedHashSet<>();
        for (Word word : words) {
            positions.add(word.getPosition());
        }
        return new ArrayList<>(positions);
    }

    /**
     * Resolves the ids of the existing Phrase nodes (from the preprocessed text graph) that correspond to the phrases of the given noun mappings,
     * with one batched lookup per {@value CypherBatches#CHUNK_SIZE} phrases. Phrases are matched by phrase type and exact word positions, starting from
     * the indexed position of their first word; only ids are loaded, never {@code PhraseNode} objects.
     *
     * @param mappings   the domain noun mappings
     * @param unresolved receives one description per phrase that has no contained words or no matching Phrase node
     * @return per noun-mapping ardocoId, the distinct Phrase ids of the phrases that were matched
     */
    public Map<String, List<String>> resolvePhraseIds(Collection<NounMapping> mappings, List<String> unresolved) {
        Map<String, List<String>> phraseIdsByMapping = new LinkedHashMap<>();
        List<Map<String, Object>> lookups = new ArrayList<>();
        Map<String, String> mappingByKey = new LinkedHashMap<>();
        Map<String, String> descriptionByKey = new LinkedHashMap<>();
        for (NounMapping mapping : mappings) {
            phraseIdsByMapping.putIfAbsent(mapping.getArdocoId(), new ArrayList<>());
            int index = 0;
            for (Phrase phrase : mapping.getPhrases()) {
                List<Integer> phraseWordPositions = phrase.getContainedWords().collect(Word::getPosition).toList();
                if (phraseWordPositions.isEmpty()) {
                    unresolved.add(mapping.getArdocoId() + ": phrase without contained words");
                    continue;
                }
                String key = mapping.getArdocoId() + "#" + index++;
                lookups.add(Map.of("key", key, "type", phrase.getPhraseType().name(), "positions", phraseWordPositions));
                mappingByKey.put(key, mapping.getArdocoId());
                descriptionByKey.put(key, mapping.getArdocoId() + ": no Phrase " + phrase.getPhraseType() + " " + phraseWordPositions);
            }
        }

        Map<String, String> phraseIdByKey = new LinkedHashMap<>();
        for (List<Map<String, Object>> chunk : CypherBatches.chunk(lookups)) {
            for (Map<String, Object> row : neo4jClient.query(PHRASE_LOOKUP_QUERY).bind(chunk).to("phrases").fetch().all()) {
                phraseIdByKey.put((String) row.get("key"), (String) row.get("phraseId"));
            }
        }

        for (Map<String, Object> lookup : lookups) {
            String key = (String) lookup.get("key");
            String phraseId = phraseIdByKey.get(key);
            if (phraseId == null) {
                unresolved.add(descriptionByKey.get(key));
                continue;
            }
            List<String> phraseIds = Objects.requireNonNull(phraseIdsByMapping.get(mappingByKey.get(key)), () -> "No phrase id list for lookup " + key);
            if (!phraseIds.contains(phraseId)) {
                phraseIds.add(phraseId);
            }
        }
        return phraseIdsByMapping;
    }
}
