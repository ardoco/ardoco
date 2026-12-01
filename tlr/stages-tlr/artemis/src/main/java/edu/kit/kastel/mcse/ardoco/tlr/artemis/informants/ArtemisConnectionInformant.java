/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.informants;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.eclipse.collections.api.factory.Lists;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.store.embedding.CosineSimilarity;
import edu.kit.kastel.mcse.ardoco.core.api.entity.ModelEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityOccurrence;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityToModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.common.similarity.SimilarityUtils;
import edu.kit.kastel.mcse.ardoco.core.common.util.Environment;
import edu.kit.kastel.mcse.ardoco.core.configuration.Configurable;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Informant;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingConfiguration;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingCreator;
import edu.kit.kastel.mcse.ardoco.llm.embedding.EmbeddingPlatform;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategy;
import edu.kit.kastel.mcse.ardoco.tlr.models.informants.LlmCache;

/**
 * Base class for Artemis informants that create trace links between named architecture entities and model entities.
 * <p>
 * This informant provides common matching functionality for concrete connection informants, including strong and weak name-based similarity checks,
 * embedding-based similarity checks, and trace-link creation for all occurrences of a matched named architecture entity. Subclasses define the concrete model
 * elements to match against and decide how the resulting trace links and unlinked entities are added to the Artemis connection state.
 * </p>
 */
@Deterministic
public abstract class ArtemisConnectionInformant extends Informant {
    public static final double DEFAULT_PROBABILITY = 0.92;
    public static final double EMBEDDING_SIMILARITY_THRESHOLD = 0.6;

    protected static final Logger logger = LoggerFactory.getLogger(ArtemisConnectionInformant.class);
    protected final ArtemisNerStrategy strategy;
    private final Map<ModelEntity, List<Embedding>> modelEntityEmbeddings = new LinkedHashMap<>();
    private final Map<NamedArchitectureEntity, List<Embedding>> namedArchitectureEntityEmbeddings = new LinkedHashMap<>();
    private @Nullable EmbeddingCreator embeddingCreator;

    /** The embedding platform used unless the configuration selects another one. */
    static final EmbeddingPlatform DEFAULT_EMBEDDING_PLATFORM = EmbeddingPlatform.OPENAI;

    @Configurable
    private EmbeddingPlatform embeddingPlatform = DEFAULT_EMBEDDING_PLATFORM;
    @Configurable
    private String embeddingModelName = "text-embedding-3-large";

    protected ArtemisConnectionInformant(DataRepository dataRepository, ArtemisNerStrategy strategy) {
        super(strategy.getId() + "ConnectionInformant", dataRepository);
        this.strategy = strategy;
    }

    protected boolean areStronglySimilar(SimilarityUtils similarityUtils, NamedArchitectureEntity namedEntity, ModelEntity modelEndpoint) {
        var entityName = namedEntity.getName();
        var modelEndpointName = Objects.requireNonNull(modelEndpoint.getName());

        if (similarityUtils.areWordsSimilar(entityName, modelEndpointName) || similarityUtils.areWordsSimilar(modelEndpointName, entityName)) {
            return true;
        }

        for (var alternativeName : namedEntity.getAlternativeNames()) {
            if (similarityUtils.areWordsSimilar(alternativeName, modelEndpointName) || similarityUtils.areWordsSimilar(modelEndpointName, alternativeName)) {
                return true;
            }
        }

        return false;
    }

    protected boolean areWeaklySimilar(SimilarityUtils similarityUtils, NamedArchitectureEntity namedEntity, ModelEntity modelEndpoint) {
        var entityNameParts = namedEntity.getNameParts();
        var modelEndpointNameParts = modelEndpoint.getNameParts();

        return similarityUtils.areWordsOfListsSimilar(entityNameParts, modelEndpointNameParts) || similarityUtils.areWordsOfListsSimilar(modelEndpointNameParts,
                entityNameParts);
    }

    protected boolean areWeaklySimilarIncludingAlternativeNameParts(SimilarityUtils similarityUtils, NamedArchitectureEntity namedEntity,
            ModelEntity modelEndpoint) {
        if (areWeaklySimilar(similarityUtils, namedEntity, modelEndpoint)) {
            return true;
        }

        var allEntityNameParts = namedEntity.getAllNameParts();
        var modelEndpointNameParts = modelEndpoint.getNameParts();

        return similarityUtils.areWordsOfListsSimilar(allEntityNameParts, modelEndpointNameParts) || similarityUtils.areWordsOfListsSimilar(
                modelEndpointNameParts, allEntityNameParts);
    }

    protected List<Embedding> getModelEndpointEmbeddings(ModelEntity modelEndpoint) {
        return this.modelEntityEmbeddings.computeIfAbsent(modelEndpoint, modelEntity -> {
            var modelEndpointNames = Lists.mutable.of(modelEntity.getName());
            return embed(modelEndpointNames);
        });
    }

    protected List<Embedding> getNamedArchitectureEntityEmbeddings(NamedArchitectureEntity namedArchitectureEntity) {
        return this.namedArchitectureEntityEmbeddings.computeIfAbsent(namedArchitectureEntity, nae -> {
            var namedArchitectureEntityNames = Lists.mutable.withAll(nae.getAlternativeNames());
            namedArchitectureEntityNames.add(nae.getName());
            return embed(namedArchitectureEntityNames);
        });
    }

    protected boolean embeddingsAreSimilar(List<Embedding> namedArchitectureEntityEmbeddings, List<Embedding> modelEndpointEmbeddings) {
        for (var namedArchitectureEntityEmbedding : namedArchitectureEntityEmbeddings) {
            for (var modelEndpointEmbedding : modelEndpointEmbeddings) {
                var similarity = CosineSimilarity.between(namedArchitectureEntityEmbedding, modelEndpointEmbedding);
                if (similarity >= EMBEDDING_SIMILARITY_THRESHOLD) {
                    logger.debug("Similarity of {}", similarity);
                    return true;
                }
            }
        }
        return false;
    }

    protected List<TraceLink<NamedArchitectureEntityOccurrence, ModelEntity>> createTraceLinks(NamedArchitectureEntity namedEntity, ModelEntity modelEntity) {
        List<TraceLink<NamedArchitectureEntityOccurrence, ModelEntity>> traceLinks = new ArrayList<>();

        for (var occurrence : namedEntity.getOccurrences()) {
            traceLinks.add(new NamedArchitectureEntityToModelTraceLink(occurrence, modelEntity, this, DEFAULT_PROBABILITY));
        }

        return traceLinks;
    }

    /**
     * Writes new embeddings to the cache, which otherwise keeps them in memory until the JVM shuts down.
     */
    @Override
    protected void after() {
        if (embeddingCreator != null) {
            LlmCache.cacheManager().flush();
        }
    }

    private List<Embedding> embed(List<String> names) {
        var vectors = getEmbeddingCreator().calculateEmbeddings(names);
        return vectors.stream().map(Embedding::from).toList();
    }

    private EmbeddingCreator getEmbeddingCreator() {
        if (embeddingCreator == null) {
            embeddingCreator = EmbeddingCreator.create(embeddingConfiguration(), LlmCache.cacheManager());
        }
        return embeddingCreator;
    }

    EmbeddingConfiguration embeddingConfiguration() {
        return EmbeddingConfiguration.builder(embeddingPlatform).modelName(embeddingModelName).environment(Environment::getEnv).build();
    }
}
