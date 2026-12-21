/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.collections.api.list.ImmutableList;
import org.springframework.stereotype.Component;

import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.architecture.Deterministic;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.recommendation.RecommendedInstanceNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.textextraction.NounMappingNode;

/**
 * Maps a domain {@link RecommendedInstance} to the properties and link targets of a Neo4j {@link RecommendedInstanceNode}.
 * Name/type mappings are linked to existing {@link NounMappingNode}s by {@code ardocoId} (see {@code RecommendedInstanceRepository}).
 */
@Deterministic
@Component
public class RecommendedInstanceMapper {

    /**
     * Scalar properties of the RecommendedInstance node, for {@code RecommendedInstanceRepository#saveWithMappings} and
     * {@code RecommendedInstanceRepository#saveAllWithMappings}, including the aggregation function and claims of the confidence the instance
     * collected from its claimants ({@link ConfidenceProperties}).
     * <p>
     * The keys must equal the field names of {@link RecommendedInstanceNode}: Spring Data maps those fields 1:1, so a node read through
     * {@code RecommendedInstanceRepository} carries these values.
     *
     * @param recommendedInstance the domain recommended instance
     * @param metamodel           the metamodel of the owning recommendation state
     * @return property map (mutable, may contain {@code null} values)
     */
    public Map<String, Object> toProperties(RecommendedInstance recommendedInstance, Metamodel metamodel) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("name", recommendedInstance.getName());
        props.put("type", recommendedInstance.getType());
        props.put("probability", recommendedInstance.getProbability());
        props.put("metamodel", metamodel.name());
        ConfidenceProperties.put(props, recommendedInstance.getConfidenceCopy());
        return props;
    }

    /**
     * Distinct ardocoIds of the given noun mappings, in iteration order.
     *
     * @param mappings the noun mappings
     * @return their distinct ardocoIds
     */
    public static List<String> ardocoIdsOf(ImmutableList<NounMapping> mappings) {
        Set<String> ids = new LinkedHashSet<>();
        for (NounMapping mapping : mappings) {
            ids.add(mapping.getArdocoId());
        }
        return new ArrayList<>(ids);
    }
}
