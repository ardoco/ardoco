/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.util.List;
import java.util.TreeSet;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ClassUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeFile;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityOccurrence;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.text.SentenceEntity;

/**
 * The trace-link statements hint the index on the label that {@link TraceLinkPersistenceService#indexLabel(String)} returns, and Neo4j rejects a
 * hint whose label the node pattern does not carry. These tests pin that every endpoint kind gets a label set containing its index label and that a
 * label set without an indexed label is refused.
 */
class TraceLinkIndexLabelTest {

    @Test
    @DisplayName("The label set of every trace-link endpoint kind contains the label of the index its hinted lookup uses")
    void everyEndpointLabelSetContainsItsIndexLabel() {
        List<Object> endpoints = List.of(Mockito.mock(SentenceEntity.class), Mockito.mock(RecommendedInstance.class), new NamedArchitectureEntityOccurrence(
                "README.md", 3), new ArchitectureComponent("PingService", "id_comp_ping", new TreeSet<>(), new TreeSet<>(), new TreeSet<>(), "Service"),
                new ClassUnit("id_cls_ping", new CodeItemRepository(), "PingService", new TreeSet<>()), new CodeFile("README", List.of("docs"), "md", null),
                new Object());

        for (Object endpoint : endpoints) {
            String labels = TraceLinkPersistenceService.getEndpointLabels(endpoint);
            String indexLabel = TraceLinkPersistenceService.indexLabel(labels);
            Assertions.assertTrue(List.of(labels.split(":")).contains(indexLabel), labels + " must contain the index label " + indexLabel);
        }
    }

    @Test
    @DisplayName("A label set without RecommendedInstance or Traceable has no index and is refused with a message naming it")
    void labelSetWithoutIndexedLabelIsRefused() {
        IllegalStateException failure = Assertions.assertThrows(IllegalStateException.class, () -> TraceLinkPersistenceService.indexLabel("Foo"));

        Assertions.assertTrue(failure.getMessage().contains("Foo"), failure.getMessage());
    }
}
