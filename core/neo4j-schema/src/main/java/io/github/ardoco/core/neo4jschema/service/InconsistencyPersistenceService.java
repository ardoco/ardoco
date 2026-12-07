/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.kit.kastel.mcse.ardoco.core.api.PreprocessingData;
import edu.kit.kastel.mcse.ardoco.core.api.entity.ModelEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.ModelInconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.TextInconsistency;
import edu.kit.kastel.mcse.ardoco.id.types.ModelEntityAbsentFromTextInconsistency;
import edu.kit.kastel.mcse.ardoco.id.types.TextEntityAbsentFromModelInconsistency;
import io.github.ardoco.core.neo4jschema.CypherRows;
import io.github.ardoco.core.neo4jschema.adapter.Neo4jTextInconsistency;
import io.github.ardoco.core.neo4jschema.entities.architecturemodel.ArchitectureItemNode;
import io.github.ardoco.core.neo4jschema.entities.codemodel.CodeItemNode;
import io.github.ardoco.core.neo4jschema.entities.inconsistencies.ArchitectureType;
import io.github.ardoco.core.neo4jschema.entities.inconsistencies.InconsistencyNodeVisitor;
import io.github.ardoco.core.neo4jschema.entities.inconsistencies.ModelInconsistencyNode;
import io.github.ardoco.core.neo4jschema.entities.inconsistencies.TextInconsistencyNode;
import io.github.ardoco.core.neo4jschema.entities.tracelink.TraceableNode;
import io.github.ardoco.core.neo4jschema.mapper.ArchitectureModelMapper;
import io.github.ardoco.core.neo4jschema.mapper.CodeModelMapper;
import io.github.ardoco.core.neo4jschema.repository.inconsistencies.InconsistencyNodeRepository;

@Service
public class InconsistencyPersistenceService implements InconsistencyNodeVisitor<Optional<Inconsistency>> {

    private static final Logger logger = LoggerFactory.getLogger(InconsistencyPersistenceService.class);
    private static final String REASON = "reason";
    private static final String MATCHES = "matches";
    private static final String SENTENCE_NUMBER = "sentenceNumber";
    private static final String TEXT_CONTEXT = "unresolved text inconsistency";
    private static final String MODEL_CONTEXT = "unresolved model inconsistency";

    private static final int WRITE_CHUNK_SIZE = 2000;

    private static final String TEXT_INCONSISTENCY_QUERY = """
            UNWIND $rows AS row
            OPTIONAL MATCH (s:Sentence {sentenceNumber: row.sentenceIndex}) USING INDEX SEEK s:Sentence(sentenceNumber)
            WHERE EXISTS { MATCH (:Text {ardocoId: $textId})-[:HAS_SENTENCE]->(s) }
            WITH row, collect(s) AS targets
            FOREACH (s IN CASE WHEN size(targets) = 1 THEN targets ELSE [] END |
                MERGE (s)-[:HAS_INCONSISTENCY]->(i:TextInconsistency:Inconsistency {reason: row.reason, type: row.type, confidence: row.confidence})
                ON CREATE SET i.id = randomUUID(), i.name = row.name, i.sentenceNumber = row.sentenceNumber)
            WITH row, size(targets) AS matches
            WHERE matches <> 1
            RETURN row.sentenceNumber AS sentenceNumber, row.reason AS reason, matches
            """;

    private static final String MODEL_INCONSISTENCY_QUERY = """
            UNWIND $rows AS row
            OPTIONAL MATCH (t:Traceable {ardocoId: row.uid}) USING INDEX SEEK t:Traceable(ardocoId)
            WHERE t:ArchitectureItem OR t:CodeItem
            WITH row, collect(t) AS targets
            FOREACH (t IN CASE WHEN size(targets) = 1 THEN targets ELSE [] END |
                MERGE (t)-[:HAS_INCONSISTENCY]->(i:ModelInconsistency:Inconsistency {reason: row.reason})
                ON CREATE SET i.id = randomUUID(), i.modelArdocoId = row.uid, i.type = "ModelEntityAbsentFromText")
            WITH row, size(targets) AS matches
            WHERE matches <> 1
            RETURN row.uid AS uid, row.reason AS reason, matches
            """;

    private final InconsistencyNodeRepository inconsistencyRepository;
    private final Neo4jClient neo4jClient;

    private final ArchitectureModelMapper archMapper;
    private final CodeModelMapper codeMapper;

    public InconsistencyPersistenceService(ArchitectureModelMapper archMapper, CodeModelMapper codeMapper, InconsistencyNodeRepository inconsistencyRepository,
            Neo4jClient neo4jClient) {
        this.archMapper = archMapper;
        this.codeMapper = codeMapper;
        this.inconsistencyRepository = inconsistencyRepository;
        this.neo4jClient = neo4jClient;
    }

    /**
     * Adds a collection of inconsistencies to the database in one batched {@code UNWIND} query per inconsistency kind (chunks of at most
     * {@value #WRITE_CHUNK_SIZE} rows); no entity is loaded. A text inconsistency carries the 1-based sentence number of the output file and is attached
     * to the {@code Sentence} with {@code sentenceNumber = n - 1} of the run's text ({@code Text {ardocoId: PreprocessingData.ID}}); the inconsistency
     * node keeps the 1-based number. A model inconsistency is attached to the architecture or code item with its uid. {@code MERGE} on (sentence, reason,
     * type, exact confidence) for a text inconsistency and on (parent, reason) for a model inconsistency keeps the write idempotent. A missing or ambiguous
     * parent, or an unknown inconsistency type, is logged as one ERROR and thrown as a
     * {@link MissingLinkTargetException} after the last chunk; the call runs in one transaction, so the exception rolls back all of its rows.
     *
     * @param inconsistencies The collection of inconsistencies to be added to the database. This collection can contain both model-based and text-based
     *                        inconsistencies.
     * @return true if every inconsistency was attached
     */
    @Transactional
    public boolean addInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
        Map<String, Map<String, Object>> textRows = new LinkedHashMap<>();
        Map<String, Map<String, Object>> modelRows = new LinkedHashMap<>();
        LinkTargetErrors errors = new LinkTargetErrors("Inconsistency");

        for (Inconsistency inconsistency : inconsistencies) {
            String reason = inconsistency.getReason();
            if (inconsistency instanceof ModelInconsistency mi) {
                String uid = mi.getModelInstanceUid();
                modelRows.put(uid + "\n" + reason, Map.of("uid", uid, REASON, reason));
            } else if (inconsistency instanceof TextInconsistency ti) {
                Map<String, Object> row = textRow(ti, reason);
                textRows.put(row.get(SENTENCE_NUMBER) + "\n" + reason + "\n" + row.get("type") + "\n" + row.get("confidence"), row);
            } else {
                errors.missing("unknown inconsistency type", 1, inconsistency.getClass().getName());
            }
        }

        forEachUnresolvedRow(textRows.values(), chunk -> neo4jClient.query(TEXT_INCONSISTENCY_QUERY)
                .bind(PreprocessingData.ID)
                .to("textId")
                .bind(chunk)
                .to("rows")
                .fetch()
                .all(), unresolved -> errors.recordEdge("HAS_INCONSISTENCY (Sentence)", "sentence " + unresolved.get(SENTENCE_NUMBER), CypherRows.required(
                        unresolved, REASON, String.class, TEXT_CONTEXT), CypherRows.required(unresolved, MATCHES, Number.class, TEXT_CONTEXT).longValue(), 1));
        forEachUnresolvedRow(modelRows.values(), chunk -> neo4jClient.query(MODEL_INCONSISTENCY_QUERY).bind(chunk).to("rows").fetch().all(),
                unresolved -> errors.recordEdge("HAS_INCONSISTENCY (model item)", CypherRows.required(unresolved, "uid", String.class, MODEL_CONTEXT),
                        CypherRows.required(unresolved, REASON, String.class, MODEL_CONTEXT), CypherRows.required(unresolved, MATCHES, Number.class,
                                MODEL_CONTEXT).longValue(), 1));
        errors.throwIfAny(logger);
        return true;
    }

    private static Map<String, Object> textRow(TextInconsistency ti, String reason) {
        int sentenceNumber = ti.getSentenceNumber();
        String type = ti.getType();
        double confidence = -1.0;
        String name = "unknown";
        if (ti instanceof TextEntityAbsentFromModelInconsistency team) {
            confidence = team.confidence();
            name = team.name();
        }
        Map<String, Object> row = new HashMap<>();
        row.put(SENTENCE_NUMBER, sentenceNumber);
        row.put("sentenceIndex", sentenceNumber - 1);
        row.put("name", name);
        row.put("confidence", confidence);
        row.put(REASON, reason);
        row.put("type", type);
        return row;
    }

    /**
     * Runs the query once per chunk of at most {@value #WRITE_CHUNK_SIZE} rows and passes every row it returns to the consumer.
     */
    private static void forEachUnresolvedRow(Collection<Map<String, Object>> rows, Function<List<Map<String, Object>>, Collection<Map<String, Object>>> query,
            Consumer<Map<String, Object>> onUnresolved) {
        for (List<Map<String, Object>> chunk : chunk(new ArrayList<>(rows))) {
            for (Map<String, Object> unresolved : query.apply(chunk)) {
                onUnresolved.accept(unresolved);
            }
        }
    }

    private static List<List<Map<String, Object>>> chunk(List<Map<String, Object>> rows) {
        List<List<Map<String, Object>>> chunks = new ArrayList<>();
        for (int start = 0; start < rows.size(); start += WRITE_CHUNK_SIZE) {
            chunks.add(rows.subList(start, Math.min(start + WRITE_CHUNK_SIZE, rows.size())));
        }
        return chunks;
    }

    /**
     * Retrieves all inconsistencies from the database and maps them to their corresponding domain objects.
     *
     * @return A collection of Inconsistency objects representing all inconsistencies currently stored in the database. This collection can contain both
     *         model-based and text-based inconsistencies.
     */
    @Transactional(readOnly = true)
    public Collection<? extends Inconsistency> getInconsistencies() {
        return inconsistencyRepository.findAllWithRelationships()
                .stream()
                .flatMap(node -> node.accept(this).stream()) // Use Visitor pattern to map each database node
                .toList();
    }

    /**
     * Deletes a collection of inconsistencies from the database.
     *
     * @param inconsistencies The collection of inconsistencies to be deleted from the database. This collection can contain both model-based and text-based
     *                        inconsistencies.
     */
    @Transactional
    public void deleteInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
        List<String> modelIds = new ArrayList<>();
        List<Integer> sentenceNumbers = new ArrayList<>();

        for (Inconsistency inc : inconsistencies) {
            if (inc instanceof ModelInconsistency mi) {
                modelIds.add(mi.getModelInstanceUid());
            } else if (inc instanceof TextInconsistency ti) {
                sentenceNumbers.add(ti.getSentenceNumber() - 1);
            }
        }

        if (!modelIds.isEmpty()) {
            inconsistencyRepository.deleteByModelUids(modelIds);
        }
        if (!sentenceNumbers.isEmpty()) {
            inconsistencyRepository.deleteBySentenceNumbers(sentenceNumbers);
        }
        logger.debug("Deleted {} inconsistencies ({} model-based, {} text-based).", inconsistencies.size(), modelIds.size(), sentenceNumbers.size());
    }

    /**
     * Deletes all inconsistencies that are associated with architecture items.
     */
    @Transactional
    public void deleteInconsistenciesOfArchitectureItems() {
        inconsistencyRepository.deleteInconsistenciesForArchitectureItems();
    }

    /**
     * Deletes all inconsistencies that are associated with code items.
     */
    @Transactional
    public void deleteInconsistenciesOfCodeItems() {
        inconsistencyRepository.deleteInconsistenciesForCodeItems();
    }

    /**
     * Deletes all inconsistencies that are associated with sentences in the text.
     */
    @Transactional
    public void deleteTextInconsistencies() {
        inconsistencyRepository.deleteTextInconsistencies();
    }

    /**
     * Deletes all inconsistencies from the database, regardless of their type or association. Use with caution, as this will remove all inconsistency data.
     */
    @Transactional
    public void deleteAllInconsistencies() {
        inconsistencyRepository.deleteAll();
    }

    @Override
    public Optional<Inconsistency> visit(ModelInconsistencyNode node) {
        TraceableNode modelNode = node.getTraceableNode();
        if (modelNode == null) {
            // Can only come from data written before model deletes removed attached inconsistencies; skip instead of failing the whole load.
            logger.warn("Skipping orphaned model inconsistency {} (its model element no longer exists)", node.getId());
            return Optional.empty();
        }

        ModelEntity modelEntity = (modelNode.getModelType() == ArchitectureType.ARCHITECTURE) ?
                archMapper.mapItem((ArchitectureItemNode) modelNode) :
                codeMapper.toDomain((CodeItemNode) modelNode);

        return Optional.of(new ModelEntityAbsentFromTextInconsistency(modelEntity));
    }

    @Override
    public Optional<Inconsistency> visit(TextInconsistencyNode node) {
        return Optional.of(new Neo4jTextInconsistency(node.getName(), node.getSentenceNumber(), node.getConfidence()));
    }

}
