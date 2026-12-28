/* Licensed under MIT 2023-2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.kit.kastel.mcse.ardoco.core.api.text.DependencyTag;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherBatches;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.CypherRows;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jSentence;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jText;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jWord;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.PhraseNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.SentenceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.documentation.TextNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.DocumentationMapper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.documentation.TextNodeRepository;

/**
 * Writes the preprocessed documentation text (the text with its sentences, words, phrases and dependencies) into the graph and reads it back; it also
 * checks whether a text is stored and deletes one.
 */
@Deterministic
@Service
public class DocumentationPersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentationPersistenceService.class);

    private static final String ARDOCO_ID = "ardocoId";
    private static final String POSITION = "position";
    private static final String FROM_ID = "fromId";
    private static final String SENTENCE_LABEL = "Sentence";
    private static final String PHRASE_LABEL = "Phrase";

    private static final String PAGED_SENTENCE_QUERY = """
            MATCH (t:Text {ardocoId: $id})-[:HAS_SENTENCE]->(s:Sentence)
            WHERE s.sentenceNumber >= $skip AND s.sentenceNumber < ($skip + $limit)

            OPTIONAL MATCH (s)-[:CONTAINS_WORD]->(w:Word)
            WITH s, collect(DISTINCT w) AS words

            OPTIONAL MATCH (s)-[:HAS_ROOT_PHRASE]->(root:Phrase)
            OPTIONAL MATCH (root)-[:HAS_CHILD_PHRASE*0..]->(p:Phrase)

            WITH s, words,
                 collect(DISTINCT elementId(root)) AS rootIds,
                 collect(DISTINCT p) AS allPhrases

            RETURN s {.*,
                      words: [word IN words | word {.*}],
                      rootPhraseIds: rootIds,
                      phrases: [phrase IN allPhrases | phrase {
                          .*,
                          id: elementId(phrase),
                          childIds: [(phrase)-[:HAS_CHILD_PHRASE]->(child) | elementId(child)],
                          containedWords: [(phrase)-[:CONTAINS_WORD]->(cw:Word) | cw.position]
                      }]
                     } AS sentenceData
            ORDER BY s.sentenceNumber ASC
            """;

    private static final String DEPENDENCY_QUERY = """
            MATCH (t:Text {ardocoId: $id})-[:HAS_SENTENCE]->(:Sentence)-[:CONTAINS_WORD]->(source:Word)
            MATCH (source)-[rel:DEPENDENCY]->(target:Word)
            RETURN source.position AS sourcePos, target.position AS targetPos, rel.dependencyType AS type, rel.outgoingIndex AS outgoingIndex,
                rel.incomingIndex AS incomingIndex
            """;

    private final TextNodeRepository textRepository;
    private final DocumentationMapper documentationMapper;
    private final Neo4jClient neo4jClient;

    public DocumentationPersistenceService(TextNodeRepository textRepository, DocumentationMapper mapper, Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
        this.textRepository = textRepository;
        this.documentationMapper = mapper;
    }

    /**
     * Checks if a preprocessed TextNode exists in the Neo4j database for the given identifier. This method performs a simple existence check using the
     * TextNodeRepository, which is optimized for this purpose.
     *
     * @param identifier The identifier to check for the existence of a corresponding TextNode in the database.
     * @return true if a TextNode with the given identifier exists, false otherwise.
     */
    @Transactional(readOnly = true)
    public boolean hasPreprocessedText(String identifier) {
        return textRepository.existsByArdocoId(identifier);
    }

    /**
     * Loads a preprocessed Text from the Neo4j database based on the provided identifier. This method performs a deep fetch of the TextNode and its related
     * entities to reconstruct the domain Text object. If no TextNode is found for the given identifier, it returns an empty Optional.
     *
     * @param identifier The identifier used to locate the TextNode in the database
     * @return The domain Text object reconstructed from the TextNode, or an empty Optional if no matching TextNode is found.
     */
    @Transactional(readOnly = true)
    public Optional<Text> loadPreprocessedText(String identifier) {
        // Only an existence check is needed here; the sentences/words/phrases are streamed via the paged Cypher queries below.
        // findByArdocoId now fully hydrates the graph, so avoid calling it just to null-check.
        if (!textRepository.existsByArdocoId(identifier)) {
            logger.debug("No preprocessed text found for id: {}", identifier);
            return Optional.empty();
        }

        Map<Integer, Neo4jWord> globalWordMap = new LinkedHashMap<>();
        List<Neo4jSentence> allDomainSentences = new ArrayList<>();

        // Use manual pagination for sentences to avoid many individual queries when using the repositorys findByArdocoId() method and then mapping.
        int pageSize = 100;
        int currentSkip = 0;
        boolean hasMore = true;

        while (hasMore) {
            var rows = neo4jClient.query(PAGED_SENTENCE_QUERY).bind(identifier).to("id").bind(currentSkip).to("skip").bind(pageSize).to("limit").fetch().all();

            if (rows.isEmpty()) {
                hasMore = false;
            } else {
                for (Map<String, Object> row : rows) {
                    Map<String, Object> data = CypherRows.required(row, "sentenceData", Map.class, "sentence page of text " + identifier);
                    SentenceNode sNode = documentationMapper.convertMapToSentenceNode(data);
                    allDomainSentences.add(documentationMapper.mapSentenceToDomain(sNode, globalWordMap));
                }
                currentSkip += pageSize;
            }
        }
        documentationMapper.linkNeighboursAcrossSentences(globalWordMap);

        // Fetch dependencies between words; the graph returns them in no defined order, the stored indexes give the parser's order back
        List<DocumentationMapper.WordDependency> dependencies = new ArrayList<>();
        neo4jClient.query(DEPENDENCY_QUERY).bind(identifier).to("id").fetch().all().forEach(row -> {
            String dependencyContext = "dependency of text " + identifier;
            Integer sPos = CypherRows.required(row, "sourcePos", Long.class, dependencyContext).intValue();
            Integer tPos = CypherRows.required(row, "targetPos", Long.class, dependencyContext).intValue();
            String type = CypherRows.required(row, "type", String.class, dependencyContext);

            Neo4jWord sourceWord = globalWordMap.get(sPos);
            Neo4jWord targetWord = globalWordMap.get(tPos);

            if (sourceWord != null && targetWord != null) {
                try {
                    DependencyTag tag = DependencyTag.valueOf(type);
                    dependencies.add(new DocumentationMapper.WordDependency(sourceWord, targetWord, tag, indexOrUnknown(row.get("outgoingIndex")),
                            indexOrUnknown(row.get("incomingIndex"))));
                } catch (IllegalArgumentException e) {
                    logger.warn("Unknown Dependency Tag encountered: {}", type);
                }
            }
        });
        DocumentationMapper.addDependenciesInStoredOrder(dependencies);

        return Optional.of(new Neo4jText(allDomainSentences));
    }

    /**
     * Saves the provided domain Text object into the Neo4j database. This method first deletes any existing TextNode associated with the given documentId to
     * ensure that stale data is not retained. Then, it converts the domain Text into a TextNode entity using the DocumentationMapper and persists it using the
     * TextNodeRepository.
     *
     * @param domainText The domain Text object to be saved into the database.
     * @param documentId The identifier to associate with the saved TextNode entity, used for future retrieval and deletion operations.
     */

    @Transactional
    public void savePreprocessedText(Text domainText, String documentId) {
        deletePreprocessedText(documentId);
        TextNode textNode = documentationMapper.toNode(domainText, documentId);
        persistTextBatched(textNode);
    }

    /**
     * Persists the already-built {@link TextNode} graph (see {@link DocumentationMapper#toNode}) via targeted, batched Cypher instead of
     * {@code textRepository.save(TextNode)}: a plain Spring Data cascade walks the whole cyclic Sentence/Word/Phrase/Dependency graph with its own
     * per-node id resolution. {@code toNode} already assigns every id exactly as before (deterministic {@code Sentence.ardocoId}, matching what
     * {@code TraceLinkPersistenceService} independently recomputes for SENTENCE_* trace links) and already creates one {@link PhraseNode} per domain
     * phrase (a phrase reachable from multiple ancestors - {@code getSubphrases()} returns the full transitive descendant set, not just direct
     * children - stays one physical node); this method only replaces the final persistence step.
     */
    private void persistTextBatched(TextNode textNode) {
        neo4jClient.query("CREATE (t:Text {id: $id, ardocoId: $ardocoId})")
                .bind(UUID.randomUUID().toString())
                .to("id")
                .bind(textNode.getArdocoId())
                .to(ARDOCO_ID)
                .run();

        List<SentenceNode> sentences = textNode.getSentences();

        createSentenceNodes(sentences);
        createWordNodes(sentences);
        Map<PhraseNode, String> phraseIds = collectPhrases(sentences);
        createPhraseNodes(phraseIds);

        createHasSentenceEdges(textNode.getArdocoId(), sentences);
        LinkTargetErrors errors = new LinkTargetErrors("Text " + textNode.getArdocoId());
        createNextSentenceEdges(sentences, errors);
        createContainsWordEdges(sentences, errors);
        createNextWordEdges(sentences, errors);
        createDependencyEdges(sentences, errors);
        createHasRootPhraseEdges(sentences, phraseIds, errors);
        createPhraseContainsWordEdges(phraseIds, errors);
        createHasChildPhraseEdges(phraseIds, errors);
        errors.throwIfAny(logger);
    }

    private void createSentenceNodes(List<SentenceNode> sentences) {
        List<Map<String, Object>> items = new ArrayList<>(sentences.size());
        for (SentenceNode s : sentences) {
            items.add(Map.of(ARDOCO_ID, s.getArdocoId(), "sentenceNumber", s.getSentenceNumber(), "text", s.getText()));
        }
        runBatchedCreate("CREATE (n:Sentence:Traceable) SET n += item", items);
    }

    private void createWordNodes(List<SentenceNode> sentences) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (SentenceNode s : sentences) {
            for (var w : s.getWords()) {
                Map<String, Object> props = new LinkedHashMap<>();
                props.put("id", UUID.randomUUID().toString());
                props.put(POSITION, w.getPosition());
                CypherBatches.putIfNotNull(props, "text", w.getText());
                CypherBatches.putIfNotNull(props, "lemma", w.getLemma());
                CypherBatches.putIfNotNull(props, "posTag", w.getPosTag());
                items.add(props);
            }
        }
        runBatchedCreate("CREATE (n:Word) SET n += item", items);
    }

    /**
     * Collects every {@link PhraseNode} reachable from the sentences' root phrases once, in the order in which the walk first reaches it, and assigns
     * each a fresh id, so that every run writes the phrases in the same order. {@link PhraseNode} does not override {@code equals}, so the map
     * compares the node objects, of which {@code toNode} creates one per domain phrase. {@code getChildPhrases()} already holds the full transitive
     * descendant set (not just direct children), so a plain reachability walk discovers every phrase exactly once regardless of how many ancestors
     * point to it.
     */
    private Map<PhraseNode, String> collectPhrases(List<SentenceNode> sentences) {
        Map<PhraseNode, String> phraseIds = new LinkedHashMap<>();
        Deque<PhraseNode> stack = new ArrayDeque<>();
        for (SentenceNode s : sentences) {
            stack.addAll(s.getRootPhrases());
        }
        while (!stack.isEmpty()) {
            PhraseNode phrase = stack.pop();
            if (phraseIds.containsKey(phrase)) {
                continue;
            }
            phraseIds.put(phrase, UUID.randomUUID().toString());
            stack.addAll(phrase.getChildPhrases());
        }
        return phraseIds;
    }

    private void createPhraseNodes(Map<PhraseNode, String> phraseIds) {
        List<Map<String, Object>> items = new ArrayList<>(phraseIds.size());
        for (Map.Entry<PhraseNode, String> entry : phraseIds.entrySet()) {
            PhraseNode phrase = entry.getKey();
            Map<String, Object> props = new LinkedHashMap<>();
            props.put("id", entry.getValue());
            CypherBatches.putIfNotNull(props, "text", phrase.getText());
            CypherBatches.putIfNotNull(props, "phraseType", phrase.getPhraseType());
            items.add(props);
        }
        runBatchedCreate("CREATE (n:Phrase) SET n += item", items);
    }

    private void runBatchedCreate(String createClause, List<Map<String, Object>> items) {
        if (items.isEmpty()) {
            return;
        }
        for (List<Map<String, Object>> chunk : CypherBatches.chunk(items)) {
            neo4jClient.query("UNWIND $items AS item\n" + createClause).bind(chunk).to("items").run();
        }
    }

    private void createHasSentenceEdges(String textArdocoId, List<SentenceNode> sentences) {
        List<String> sentenceIds = sentences.stream().map(SentenceNode::getArdocoId).toList();
        runBatchedMatchedEdges("""
                MATCH (t:Text {ardocoId: $textArdocoId})
                UNWIND $ids AS sId
                MATCH (s:Sentence {ardocoId: sId})
                CREATE (t)-[:HAS_SENTENCE]->(s)
                """, Map.of("textArdocoId", textArdocoId), "ids", sentenceIds);
    }

    private void createNextSentenceEdges(List<SentenceNode> sentences, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (int i = 0; i < sentences.size() - 1; i++) {
            edges.add(Map.of(FROM_ID, sentences.get(i).getArdocoId(), "toId", sentences.get(i + 1).getArdocoId()));
        }
        createMatchedPairEdges(SENTENCE_LABEL, ARDOCO_ID, SENTENCE_LABEL, ARDOCO_ID, "NEXT_SENTENCE", edges, errors);
    }

    private void createContainsWordEdges(List<SentenceNode> sentences, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (SentenceNode s : sentences) {
            for (var w : s.getWords()) {
                edges.add(Map.of(FROM_ID, s.getArdocoId(), "toId", w.getPosition()));
            }
        }
        createMatchedPairEdges(SENTENCE_LABEL, ARDOCO_ID, "Word", POSITION, "CONTAINS_WORD", edges, errors);
    }

    private void createNextWordEdges(List<SentenceNode> sentences, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (SentenceNode s : sentences) {
            var words = s.getWords();
            for (int i = 0; i < words.size() - 1; i++) {
                edges.add(Map.of(FROM_ID, words.get(i).getPosition(), "toId", words.get(i + 1).getPosition()));
            }
        }
        createMatchedPairEdges("Word", POSITION, "Word", POSITION, "NEXT_WORD", edges, errors);
    }

    private void createDependencyEdges(List<SentenceNode> sentences, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (SentenceNode s : sentences) {
            for (var w : s.getWords()) {
                for (var dependency : w.getDependencies()) {
                    edges.add(Map.of(FROM_ID, w.getPosition(), "toId", dependency.getTargetWord().getPosition(), "type", dependency.getDependencyType(),
                            "outgoingIndex", dependency.getOutgoingIndex(), "incomingIndex", dependency.getIncomingIndex()));
                }
            }
        }
        if (edges.isEmpty()) {
            return;
        }
        for (List<Map<String, Object>> chunk : CypherBatches.chunk(edges)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query("""
                    UNWIND $edges AS edge
                    OPTIONAL MATCH (s:Word {position: edge.fromId})
                    OPTIONAL MATCH (t:Word {position: edge.toId})
                    WITH s, t, edge
                    FOREACH (ignore IN CASE WHEN s IS NOT NULL AND t IS NOT NULL THEN [1] ELSE [] END |
                        CREATE (s)-[:DEPENDENCY {dependencyType: edge.type, outgoingIndex: edge.outgoingIndex, incomingIndex: edge.incomingIndex}]->(t))
                    WITH s, t, edge
                    WHERE s IS NULL OR t IS NULL
                    RETURN edge.fromId AS sourceId, edge.toId AS targetId, CASE WHEN s IS NULL THEN 0 ELSE 1 END AS sourceMatches,
                        CASE WHEN t IS NULL THEN 0 ELSE 1 END AS targetMatches
                    """).bind(chunk).to("edges").fetch().all());
            errors.recordEdges("DEPENDENCY", unresolved);
        }
    }

    private void createHasRootPhraseEdges(List<SentenceNode> sentences, Map<PhraseNode, String> phraseIds, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (SentenceNode s : sentences) {
            for (PhraseNode root : s.getRootPhrases()) {
                edges.add(Map.of(FROM_ID, s.getArdocoId(), "toId", phraseIds.get(root)));
            }
        }
        createMatchedPairEdges(SENTENCE_LABEL, ARDOCO_ID, PHRASE_LABEL, "id", "HAS_ROOT_PHRASE", edges, errors);
    }

    private void createPhraseContainsWordEdges(Map<PhraseNode, String> phraseIds, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (Map.Entry<PhraseNode, String> entry : phraseIds.entrySet()) {
            for (var w : entry.getKey().getContainedWords()) {
                edges.add(Map.of(FROM_ID, entry.getValue(), "toId", w.getPosition()));
            }
        }
        createMatchedPairEdges(PHRASE_LABEL, "id", "Word", POSITION, "CONTAINS_WORD", edges, errors);
    }

    private void createHasChildPhraseEdges(Map<PhraseNode, String> phraseIds, LinkTargetErrors errors) {
        List<Map<String, Object>> edges = new ArrayList<>();
        for (Map.Entry<PhraseNode, String> entry : phraseIds.entrySet()) {
            for (PhraseNode child : entry.getKey().getChildPhrases()) {
                edges.add(Map.of(FROM_ID, entry.getValue(), "toId", phraseIds.get(child)));
            }
        }
        createMatchedPairEdges(PHRASE_LABEL, "id", PHRASE_LABEL, "id", "HAS_CHILD_PHRASE", edges, errors);
    }

    private void createMatchedPairEdges(String fromLabel, String fromKey, String toLabel, String toKey, String relationshipType,
            List<Map<String, Object>> edges, LinkTargetErrors errors) {
        if (edges.isEmpty()) {
            return;
        }
        for (List<Map<String, Object>> chunk : CypherBatches.chunk(edges)) {
            List<Map<String, Object>> unresolved = new ArrayList<>(neo4jClient.query("""
                    UNWIND $edges AS edge
                    OPTIONAL MATCH (s:%s {%s: edge.fromId})
                    OPTIONAL MATCH (t:%s {%s: edge.toId})
                    WITH s, t, edge
                    FOREACH (ignore IN CASE WHEN s IS NOT NULL AND t IS NOT NULL THEN [1] ELSE [] END | CREATE (s)-[:%s]->(t))
                    WITH s, t, edge
                    WHERE s IS NULL OR t IS NULL
                    RETURN edge.fromId AS sourceId, edge.toId AS targetId, CASE WHEN s IS NULL THEN 0 ELSE 1 END AS sourceMatches,
                        CASE WHEN t IS NULL THEN 0 ELSE 1 END AS targetMatches
                    """.formatted(fromLabel, fromKey, toLabel, toKey, relationshipType)).bind(chunk).to("edges").fetch().all());
            errors.recordEdges(relationshipType, unresolved);
        }
    }

    private void runBatchedMatchedEdges(String cypher, Map<String, Object> scalarParams, String listParamName, List<?> listParam) {
        if (listParam.isEmpty()) {
            return;
        }
        for (List<?> chunk : CypherBatches.chunk(listParam)) {
            var spec = neo4jClient.query(cypher);
            var boundSpec = spec.bindAll(scalarParams);
            boundSpec.bind(chunk).to(listParamName).run();
        }
    }

    /**
     * Deletes a preprocessed TextNode and all its associated child nodes from the Neo4j database based on the provided identifier. Moreover, this method also
     * deletes the trace links and the text inconsistencies of the sentences of this TextNode. Other texts keep theirs.
     *
     * @param identifier The identifier used to locate the TextNode in the database for deletion.
     */
    @Transactional
    public void deletePreprocessedText(String identifier) {
        textRepository.deleteByArdocoId(identifier);
    }

    private static int indexOrUnknown(@Nullable Object value) {
        return value instanceof Number number ? number.intValue() : -1;
    }

}
