/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema;

import java.util.Collection;
import java.util.Set;
import java.util.SortedMap;

import org.eclipse.collections.api.factory.SortedSets;
import org.eclipse.collections.api.set.sorted.ImmutableSortedSet;
import org.eclipse.collections.api.set.sorted.MutableSortedSet;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.kit.kastel.mcse.ardoco.core.api.entity.ModelEntity;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Model;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.stage.codetraceability.ArchitectureCodeTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.RecommendationModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.SentenceModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityOccurrence;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityToModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.text.SentenceEntity;
import edu.kit.kastel.mcse.ardoco.core.api.text.SimpleText;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandler;
import io.github.ardoco.core.neo4jschema.entities.runmetadata.RunMetadataNode;
import io.github.ardoco.core.neo4jschema.entities.tracelink.TraceLinkType;
import io.github.ardoco.core.neo4jschema.service.ArchitecturePersistenceService;
import io.github.ardoco.core.neo4jschema.service.CodePersistenceService;
import io.github.ardoco.core.neo4jschema.service.DocumentationPersistenceService;
import io.github.ardoco.core.neo4jschema.service.GraphExportService;
import io.github.ardoco.core.neo4jschema.service.InconsistencyPersistenceService;
import io.github.ardoco.core.neo4jschema.service.NerPersistenceService;
import io.github.ardoco.core.neo4jschema.service.ProjectPersistenceService;
import io.github.ardoco.core.neo4jschema.service.RecommendationPersistenceService;
import io.github.ardoco.core.neo4jschema.service.RunMetadataPersistenceService;
import io.github.ardoco.core.neo4jschema.service.SimpleTextPersistenceService;
import io.github.ardoco.core.neo4jschema.service.TextStatePersistenceService;
import io.github.ardoco.core.neo4jschema.service.TraceLinkPersistenceService;

/**
 * Neo4j-based implementation of the PersistenceHandler interface.
 * Delegates the demands to specific services for each model type and trace links.
 */
@Service
public class Neo4jPersistenceHandler implements PersistenceHandler {

    private static final Logger logger = LoggerFactory.getLogger(Neo4jPersistenceHandler.class);

    private final DocumentationPersistenceService documentationService;
    private final ArchitecturePersistenceService architectureService;
    private final CodePersistenceService codeService;
    private final TraceLinkPersistenceService traceLinkService;
    private final InconsistencyPersistenceService inconsistencyService;
    private final TextStatePersistenceService textStateService;
    private final RecommendationPersistenceService recommendationService;
    private final SimpleTextPersistenceService simpleTextService;
    private final ProjectPersistenceService projectService;
    private final NerPersistenceService nerService;
    private final RunMetadataPersistenceService runMetadataService;
    private final GraphExportService graphExportService;
    private final Neo4jClient neo4jClient;

    public Neo4jPersistenceHandler(DocumentationPersistenceService documentationService, ArchitecturePersistenceService architectureService,
            CodePersistenceService codeService, TraceLinkPersistenceService traceLinkService, InconsistencyPersistenceService inconsistencyService,
            TextStatePersistenceService textStateService, RecommendationPersistenceService recommendationService,
            SimpleTextPersistenceService simpleTextService, ProjectPersistenceService projectService, NerPersistenceService nerService,
            RunMetadataPersistenceService runMetadataService, GraphExportService graphExportService, Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
        this.documentationService = documentationService;
        this.architectureService = architectureService;
        this.codeService = codeService;
        this.traceLinkService = traceLinkService;
        this.inconsistencyService = inconsistencyService;
        this.textStateService = textStateService;
        this.recommendationService = recommendationService;
        this.simpleTextService = simpleTextService;
        this.projectService = projectService;
        this.nerService = nerService;
        this.runMetadataService = runMetadataService;
        this.graphExportService = graphExportService;
    }

    @Override
    public void saveModel(Metamodel metamodel, Model model) {
        logger.debug("Saving model of type: {}", metamodel);
        if (metamodel.isArchitectureModel() && model instanceof ArchitectureModel architectureModel) {
            architectureService.saveArchitectureModel(architectureModel);
        } else if (metamodel.isCodeModel() && model instanceof CodeModel codeModel) {
            codeService.saveCodeModel(codeModel);
        } else {
            throw new IllegalArgumentException("Unknown model type for persistence: " + model.getClass().getName());
        }
    }

    public @Nullable Model loadModel(Metamodel metamodel) {
        logger.debug("Loading model of type: {}", metamodel);
        if (metamodel.isCodeModel()) {
            return codeService.loadCodeModel(metamodel).orElse(null);
        } else if (metamodel.isArchitectureModel()) {
            return architectureService.loadArchitectureModel(metamodel).orElse(null);
        }
        throw new IllegalArgumentException("Unknown model type for loading: " + metamodel);
    }

    public ImmutableSortedSet<Metamodel> getStoredMetamodels() {
        MutableSortedSet<Metamodel> available = SortedSets.mutable.empty();
        available.addAll(codeService.getStoredCodeModelMetamodels());
        available.addAll(architectureService.getStoredArchitectureModelMetamodels());
        return available.toImmutable();
    }

    @Override
    public void savePreprocessedText(Text text, String identifier) {
        logger.debug("Saving preprocessed text for {}", identifier);
        this.documentationService.savePreprocessedText(text, identifier);
    }

    public @Nullable Text loadPreprocessedText(String identifier) {
        logger.debug("Loading preprocessed text for {}", identifier);

        Text text = this.documentationService.loadPreprocessedText(identifier).orElse(null);
        if (text == null) {
            logger.warn("No preprocessed text found for identifier: {}", identifier);
        }
        return text;
    }

    public boolean hasPreprocessedText(String identifier) {
        logger.debug("Checking if preprocessed text is available for {}", identifier);
        return this.documentationService.hasPreprocessedText(identifier);
    }

    @Override
    public boolean saveTraceLinks(Collection<? extends TraceLink<?, ?>> traceLinks) {
        logger.debug("Saving {} Transitive/Sentence-Model/ArchitectureCode Tracelinks", traceLinks.size());
        return this.traceLinkService.saveTracelinks(traceLinks);
    }

    public Collection<ArchitectureCodeTraceLink> loadArchitectureCodeTraceLinks() {
        logger.debug("Loading ArchitectureCodeTraceLinks from neo4j");
        Set<ArchitectureCodeTraceLink> links = this.traceLinkService.loadAllArchitectureCodeTraceLinks();
        logger.debug("Loaded {} ArchitectureCodeTraceLinks", links.size());
        return links;
    }

    public Collection<? extends TraceLink<SentenceEntity, ? extends ModelEntity>> loadTransitiveTraceLinks() {
        logger.debug("Loading TransitiveTraceLinks from neo4j");
        Set<TraceLink<SentenceEntity, ? extends ModelEntity>> transitiveLinks = this.traceLinkService.loadTransitiveTraceLinks();
        logger.debug("Loaded {} TransitiveTraceLinks", transitiveLinks.size());
        return transitiveLinks;
    }

    public Collection<SentenceModelTraceLink> loadSentenceModelTraceLinks() {
        logger.debug("Loading SentenceModelTraceLinks from neo4j");
        Set<SentenceModelTraceLink> links = this.traceLinkService.loadAllSentenceArchitectureModelTraceLinks();
        Set<SentenceModelTraceLink> codeLinks = this.traceLinkService.loadAllSentenceCodeModelTraceLinks();
        links.addAll(codeLinks);
        logger.debug("Loaded {} SentenceModelTraceLinks", links.size());
        return links;
    }

    @Override
    public boolean addInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
        logger.debug("Saving {} inconsistencies", inconsistencies.size());
        return this.inconsistencyService.addInconsistencies(inconsistencies);
    }

    public Collection<? extends Inconsistency> getInconsistencies() {
        logger.debug("Loading inconsistencies from neo4j");
        Collection<? extends Inconsistency> inconsistencies = this.inconsistencyService.getInconsistencies();
        logger.debug("Loaded {} inconsistencies", inconsistencies.size());
        return inconsistencies;
    }

    @Override
    @Transactional
    public void deleteModel(Metamodel metamodel) {
        logger.debug("Starting deletion for model: {}", metamodel);
        if (metamodel.isArchitectureModel()) {
            inconsistencyService.deleteInconsistenciesOfArchitectureItems();
            traceLinkService.deleteTraceLinksByType(TraceLinkType.ARCHITECTURE_CODE);
            traceLinkService.deleteTraceLinksByType(TraceLinkType.SENTENCE_ARCHITECTURE);
            architectureService.deleteArchitectureModel(metamodel);
        } else if (metamodel.isCodeModel()) {
            inconsistencyService.deleteInconsistenciesOfCodeItems();
            traceLinkService.deleteTraceLinksByType(TraceLinkType.ARCHITECTURE_CODE);
            traceLinkService.deleteTraceLinksByType(TraceLinkType.SENTENCE_CODE);
            codeService.deleteCodeModel(metamodel);
        }
    }

    @Override
    @Transactional
    public void deletePreprocessedText(String identifier) {
        inconsistencyService.deleteTextInconsistencies();
        traceLinkService.deleteTraceLinksByType(TraceLinkType.SENTENCE_CODE);
        traceLinkService.deleteTraceLinksByType(TraceLinkType.SENTENCE_ARCHITECTURE);
        documentationService.deletePreprocessedText(identifier);
        logger.debug("Starting cascading deletion for text: {}", identifier);
    }

    @Override
    public DatabaseContents inspectDatabase() {
        return neo4jClient.query("""
                MATCH (n)
                WITH count(n) AS nodes
                OPTIONAL MATCH (r:RunMetadata)
                RETURN nodes, count(r) > 0 AS hasRunMetadata
                """)
                .fetch()
                .one()
                .map(row -> new DatabaseContents(CypherRows.required(row, "nodes", Number.class, "node count").longValue(), CypherRows.required(row,
                        "hasRunMetadata", Boolean.class, "RunMetadata check")))
                .orElseThrow(() -> new IllegalStateException("The database check returned no row"));
    }

    /**
     * Deletes every node and relationship in the connected database with one {@code DETACH DELETE}, including data that no ArDoCo run wrote. A Neo4j
     * run calls it at its start, after {@link #inspectDatabase()} has shown that the database is empty, holds data of an earlier ArDoCo run, or that
     * the wipe is explicitly allowed; and after its export and after a failure. Point a neo4j run at a dedicated database.
     */
    @Override
    public void deleteAllData() {
        neo4jClient.query("MATCH (n) DETACH DELETE n ").run();
    }

    @Override
    public String exportGraphAsJson() {
        return graphExportService.exportAsJson();
    }

    @Override
    public void deleteInconsistencies(Collection<? extends Inconsistency> inconsistencies) {
        logger.debug("Deleting {} specific inconsistencies", inconsistencies.size());
        inconsistencyService.deleteInconsistencies(inconsistencies);
    }

    @Override
    public void deleteAllInconsistencies() {
        logger.debug("Deleting all inconsistencies from persistence");
        inconsistencyService.deleteAllInconsistencies();
    }

    @Override
    public void saveNounMapping(NounMapping nounMapping) {
        logger.debug("Saving NounMapping {}", nounMapping.getArdocoId());
        this.textStateService.saveNounMapping(nounMapping);
    }

    @Override
    public void saveNounMappings(Collection<NounMapping> nounMappings) {
        logger.debug("Saving {} NounMappings in one batch", nounMappings.size());
        this.textStateService.saveNounMappings(nounMappings);
    }

    @Override
    public void deleteNounMapping(String ardocoId) {
        logger.debug("Deleting NounMapping {}", ardocoId);
        this.textStateService.deleteNounMapping(ardocoId);
    }

    @Override
    public void deleteNounMappings(Collection<String> ardocoIds) {
        logger.debug("Deleting {} NounMappings", ardocoIds.size());
        this.textStateService.deleteNounMappings(ardocoIds);
    }

    @Override
    public void saveRecommendedInstance(RecommendedInstance recommendedInstance, Metamodel metamodel) {
        logger.debug("Saving RecommendedInstance {}", recommendedInstance.getId());
        this.recommendationService.saveRecommendedInstance(recommendedInstance, metamodel);
    }

    @Override
    public void saveRecommendedInstances(Collection<RecommendedInstance> recommendedInstances, Metamodel metamodel) {
        logger.debug("Saving {} RecommendedInstances in one batch ({})", recommendedInstances.size(), metamodel);
        this.recommendationService.saveRecommendedInstances(recommendedInstances, metamodel);
    }

    public boolean hasNounMappings() {
        return this.textStateService.hasNounMappings();
    }

    public Collection<NounMapping> loadNounMappings(Text annotatedText) {
        logger.debug("Loading NounMappings from Neo4j");
        return this.textStateService.loadAllNounMappings(annotatedText);
    }

    public boolean hasRecommendedInstances() {
        return this.recommendationService.hasRecommendedInstances();
    }

    public Collection<RecommendedInstance> loadRecommendedInstances(Metamodel metamodel, SortedMap<String, NounMapping> nounMappingsById) {
        logger.debug("Loading RecommendedInstances for {} from Neo4j", metamodel);
        return this.recommendationService.loadRecommendedInstances(metamodel, nounMappingsById);
    }

    public boolean hasRecommendationModelTraceLinks() {
        return countRecommendationModelLinks(TraceLinkType.RECOMMENDATION_ARCHITECTURE) > 0 || countRecommendationModelLinks(
                TraceLinkType.RECOMMENDATION_CODE) > 0;
    }

    private long countRecommendationModelLinks(TraceLinkType type) {
        return neo4jClient.query("""
                MATCH (:RecommendedInstance)-[r:TRACES_TO]->(:Traceable)
                WHERE r.traceLinkType = $type
                RETURN count(r) AS c
                """)
                .bind(type.name())
                .to("type")
                .fetch()
                .one()
                .map(row -> CypherRows.required(row, "c", Number.class, "count of " + type + " links").longValue())
                .orElse(0L);
    }

    @Transactional(readOnly = true)
    public Collection<RecommendationModelTraceLink> loadRecommendationModelTraceLinks(SortedMap<String, RecommendedInstance> recommendedInstancesById,
            SortedMap<String, ArchitectureItem> architectureItemsById) {
        logger.debug("Loading RecommendationModelTraceLinks (architecture) from Neo4j");
        return this.traceLinkService.loadAllRecommendationArchitectureTraceLinks(recommendedInstancesById, architectureItemsById);
    }

    public Collection<RecommendationModelTraceLink> loadRecommendationCodeTraceLinks(SortedMap<String, RecommendedInstance> recommendedInstancesById,
            SortedMap<String, CodeItem> codeItemsById) {
        logger.debug("Loading RecommendationModelTraceLinks (code) from Neo4j");
        return this.traceLinkService.loadAllRecommendationCodeTraceLinks(recommendedInstancesById, codeItemsById);
    }

    @Override
    public void saveSimpleText(SimpleText simpleText, String identifier) {
        logger.debug("Saving SimpleText for {}", identifier);
        this.simpleTextService.saveSimpleText(simpleText, identifier);
    }

    public boolean hasSimpleText(String identifier) {
        return this.simpleTextService.hasSimpleText(identifier);
    }

    public @Nullable SimpleText loadSimpleText(String identifier) {
        logger.debug("Loading SimpleText for {}", identifier);
        return this.simpleTextService.loadSimpleText(identifier).orElse(null);
    }

    @Override
    public void saveProjectMetadata(String projectName, String inputText) {
        logger.debug("Saving Project metadata for {}", projectName);
        this.projectService.saveProjectMetadata(projectName, inputText);
    }

    public boolean hasProjectMetadata(String projectName) {
        return this.projectService.hasProjectMetadata(projectName);
    }

    public @Nullable String loadProjectInputText(String projectName) {
        return this.projectService.loadProjectInputText(projectName).orElse(null);
    }

    public @Nullable String loadSoleProjectName() {
        return this.projectService.loadSoleProjectName().orElse(null);
    }

    @Override
    public void saveRunMetadataStart(String projectName, String startTimestamp, String configurationJson) {
        logger.debug("Saving run metadata start for {}", projectName);
        this.runMetadataService.saveRunMetadataStart(projectName, startTimestamp, configurationJson);
    }

    @Override
    public void saveRunMetadataFinish(String projectName, String finishTimestamp) {
        logger.debug("Saving run metadata finish for {}", projectName);
        this.runMetadataService.saveRunMetadataFinish(projectName, finishTimestamp);
    }

    public @Nullable RunMetadataNode loadRunMetadata(String projectName) {
        return this.runMetadataService.loadRunMetadata(projectName).orElse(null);
    }

    @Override
    public void saveNamedArchitectureEntity(NamedArchitectureEntity entity, ArtemisTarget target, boolean unlinked) {
        logger.debug("Saving NamedArchitectureEntity {} ({})", entity.getName(), target.getId());
        this.nerService.saveNamedArchitectureEntity(entity, target, unlinked);
    }

    @Override
    public void saveNamedArchitectureEntities(Collection<NamedArchitectureEntity> entities, ArtemisTarget target, boolean unlinked) {
        logger.debug("Saving {} NamedArchitectureEntities in one batch ({}, unlinked={})", entities.size(), target.getId(), unlinked);
        this.nerService.saveNamedArchitectureEntities(entities, target, unlinked);
    }

    public boolean hasNerNamedArchitectureEntities() {
        return this.nerService.hasNamedArchitectureEntities();
    }

    public Collection<NamedArchitectureEntity> loadNamedArchitectureEntities(Metamodel metamodel, boolean unlinkedOnly) {
        logger.debug("Loading NamedArchitectureEntities for {} (unlinkedOnly={})", metamodel, unlinkedOnly);
        return this.nerService.loadNamedArchitectureEntities(metamodel, unlinkedOnly);
    }

    public Collection<NamedArchitectureEntityToModelTraceLink> loadNerTraceLinks(Metamodel metamodel,
            SortedMap<String, NamedArchitectureEntityOccurrence> occurrencesById, SortedMap<String, ModelEntity> modelEntitiesById) {
        logger.debug("Loading NER trace links for {} from Neo4j", metamodel);
        return this.nerService.loadNerTraceLinks(metamodel, occurrencesById, modelEntitiesById);
    }

}
