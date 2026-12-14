/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.common.persistence;

import static edu.kit.kastel.mcse.ardoco.core.common.persistence.DeferredWriteTestDoubles.nounMapping;
import static edu.kit.kastel.mcse.ardoco.core.common.persistence.DeferredWriteTestDoubles.recordingHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import org.eclipse.collections.api.collection.ImmutableCollection;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.factory.SortedMaps;
import org.eclipse.collections.api.list.ImmutableList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.RecommendationModelTraceLink;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.ArtemisTarget;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.inconsistency.Inconsistency;
import edu.kit.kastel.mcse.ardoco.core.api.stage.recommendationgenerator.RecommendedInstance;
import edu.kit.kastel.mcse.ardoco.core.api.stage.textextraction.NounMapping;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.pipeline.agent.Claimant;
import edu.kit.kastel.mcse.ardoco.naer.model.NamedEntityType;

/**
 * Unit tests for the write-behind scope of {@link PersistenceBridge#withDeferredWrites}: originally noun-mapping merges, now the
 * stage-level write-behind for all five dual-write kinds (noun mappings, recommended instances, NER entities, trace links, inconsistencies), each
 * batched into one call per scope, plus noun-mapping deletions.
 */
class PersistenceBridgeDeferredWritesTest {

    private final List<String> calls = new ArrayList<>();
    private boolean failRecommendedInstanceSaves = false;

    @BeforeEach
    void setUp() {
        PersistenceBridge.setHandler(recordingHandler(this.calls, () -> this.failRecommendedInstanceSaves));
        configure("knowledgegraph");
    }

    @AfterEach
    void tearDown() {
        PersistenceBridge.clearHandler();
        configure("memory");
    }

    @Test
    @DisplayName("Outside a scope, noun-mapping deletions run immediately")
    void deletionRunsImmediatelyOutsideScope() {
        PersistenceBridge.deleteNounMapping("a");
        Assertions.assertEquals(List.of("deleteNounMapping:a"), this.calls);
    }

    @Test
    @DisplayName("In a merge scope, noun-mapping saves and deletions are both deferred; the surviving id is upserted, the obsolete id deleted last")
    void mergeScopeKeepsSurvivingIdAndDeletesObsoleteLast() {
        PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.deleteNounMapping("first");   // removeNounMapping(first, merged)
            PersistenceBridge.deleteNounMapping("second");  // removeNounMapping(second, merged)
            Assertions.assertTrue(this.calls.isEmpty(), "Deletions must be deferred inside the scope");
            PersistenceBridge.saveNounMapping(nounMapping("first")); // addNounMapping(merged), merged keeps the id of first
            Assertions.assertTrue(this.calls.isEmpty(), "Noun-mapping saves must also be deferred inside the scope, batched with the rest");
            return null;
        });
        Assertions.assertEquals(List.of("saveNounMappings:[first]", "deleteNounMappings:[second]"), this.calls);
    }

    @Test
    @DisplayName("Chained merges in one scope: all pending saves flush as one batch; an id merged away later is still deleted")
    void chainedMergesDeleteIdsMergedAwayLater() {
        PersistenceBridge.withDeferredWrites(() -> {
            // merge 1: A + B -> A
            PersistenceBridge.deleteNounMapping("A");
            PersistenceBridge.deleteNounMapping("B");
            PersistenceBridge.saveNounMapping(nounMapping("A"));
            // merge 2: A + C -> C (C is older than A)
            PersistenceBridge.deleteNounMapping("A");
            PersistenceBridge.deleteNounMapping("C");
            PersistenceBridge.saveNounMapping(nounMapping("C"));
            return null;
        });
        // One batched save for both surviving ids (A and C), not one call per save; B and the re-deleted A are deleted last.
        Assertions.assertEquals(List.of("saveNounMappings:[A, C]", "deleteNounMappings:[B, A]"), this.calls);
    }

    @Test
    @DisplayName("Recommended-instance saves are deferred to the end of the scope and batched into one call")
    void recommendedInstanceSavesAreDeferredAndDeduplicated() {
        RecommendedInstance ri = new StubRecommendedInstance("ri-1");
        PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.saveRecommendedInstance(ri, Metamodel.ARCHITECTURE_WITH_COMPONENTS);
            PersistenceBridge.deleteNounMapping("old");
            PersistenceBridge.saveRecommendedInstance(ri, Metamodel.ARCHITECTURE_WITH_COMPONENTS);
            Assertions.assertTrue(this.calls.isEmpty(), "Recommended-instance saves must be deferred inside the scope");
            return null;
        });
        Assertions.assertEquals(List.of("saveRecommendedInstances:[ri-1]", "deleteNounMappings:[old]"), this.calls);
    }

    @Test
    @DisplayName("If a deferred batch fails, the failure propagates and the rest of the scope, including deletions, is not flushed")
    void failedDeferredBatchPropagatesAndSkipsTheRest() {
        this.failRecommendedInstanceSaves = true;
        RecommendedInstance ri = new StubRecommendedInstance("ri-2");
        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, () -> PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.deleteNounMapping("first");
            PersistenceBridge.deleteNounMapping("second");
            PersistenceBridge.saveNounMapping(nounMapping("first"));
            PersistenceBridge.saveRecommendedInstance(ri, Metamodel.ARCHITECTURE_WITH_COMPONENTS);
            return null;
        }));
        Assertions.assertEquals("simulated database failure", thrown.getMessage());
        Assertions.assertEquals(List.of("saveNounMappings:[first]", "saveRecommendedInstances:[ri-2]"), this.calls,
                "Nothing after the failed batch may be flushed, in particular not the deletion of 'second'");
    }

    @Test
    @DisplayName("Nested scopes join the outer scope and flush only at its end")
    void nestedScopesJoinOuterScope() {
        PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.withDeferredWrites(() -> {
                PersistenceBridge.deleteNounMapping("x");
                return null;
            });
            Assertions.assertTrue(this.calls.isEmpty(), "Inner scope must not flush");
            return null;
        });
        Assertions.assertEquals(List.of("deleteNounMappings:[x]"), this.calls);
    }

    @Test
    @DisplayName("Collected writes are discarded, not flushed, when the scope body throws, and the exception propagates")
    void scopeDiscardsPendingWritesOnException() {
        IllegalStateException thrown = Assertions.assertThrows(IllegalStateException.class, () -> PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.saveNounMapping(nounMapping("y"));
            PersistenceBridge.deleteNounMapping("z");
            throw new IllegalStateException("pipeline failure");
        }));
        Assertions.assertEquals("pipeline failure", thrown.getMessage());
        Assertions.assertTrue(this.calls.isEmpty(),
                "A failed stage discards its pending writes instead of flushing them; the run gets wiped on failure anyway");
    }

    @Test
    @DisplayName("In memory storage nothing is written, inside or outside a scope")
    void nothingIsWrittenInMemoryStorage() {
        configure("memory");
        PersistenceBridge.deleteNounMapping("a");
        PersistenceBridge.withDeferredWrites(() -> {
            PersistenceBridge.saveNounMapping(nounMapping("b"));
            PersistenceBridge.deleteNounMapping("c");
            return null;
        });
        Assertions.assertTrue(this.calls.isEmpty());
    }

    @Test
    @DisplayName("A stage scope flushes every kind in the fixed order: NounMappings, RecommendedInstances, NER entities, trace links, " + "inconsistencies, deletions last - trace links and inconsistencies match their endpoints by id, so those must already exist")
    void stageFlushOrderCoversAllKinds() {
        RecommendedInstance ri = new StubRecommendedInstance("ri-order");
        NamedArchitectureEntity entity = new NamedArchitectureEntity("entity-order", new TreeSet<>(), List.of());
        TraceLink<?, ?> traceLink = stubTraceLink("order");
        Inconsistency inconsistency = stubInconsistency("order");

        PersistenceBridge.withDeferredWrites("stage-order", () -> {
            PersistenceBridge.deleteNounMapping("obsolete");
            PersistenceBridge.saveNounMapping(nounMapping("order"));
            PersistenceBridge.saveRecommendedInstance(ri, Metamodel.ARCHITECTURE_WITH_COMPONENTS);
            PersistenceBridge.saveNamedArchitectureEntity(entity, new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS, NamedEntityType.COMPONENT), false);
            PersistenceBridge.saveTraceLinks(List.of(traceLink));
            PersistenceBridge.addInconsistencies(List.of(inconsistency));
            Assertions.assertTrue(this.calls.isEmpty(), "Every kind must be deferred inside the scope");
            return null;
        });

        Assertions.assertEquals(List.of("saveNounMappings:[order]", "saveRecommendedInstances:[ri-order]", "saveNamedArchitectureEntities:1",
                "saveTraceLinks:1", "addInconsistencies:1", "deleteNounMappings:[obsolete]"), this.calls);
    }

    private static void configure(String storage) {
        PersistenceBridge.getInstance().applyConfiguration(SortedMaps.immutable.with("PersistenceBridge::storage", storage));
    }

    private static TraceLink<?, ?> stubTraceLink(String id) {
        RecommendedInstance ri = new StubRecommendedInstance("ri-" + id);
        ArchitectureComponent target = new ArchitectureComponent("Target-" + id, "target-" + id, new TreeSet<>(), new TreeSet<>(), new TreeSet<>(), "Service");
        return new RecommendationModelTraceLink(ri, target);
    }

    private static Inconsistency stubInconsistency(String reason) {
        return new Inconsistency() {
            @Override
            public String getReason() {
                return reason;
            }

            @Override
            public String getType() {
                return "stub";
            }

            @Override
            public ImmutableCollection<String[]> toFileOutput() {
                return Lists.immutable.empty();
            }
        };
    }

    /** Minimal {@link RecommendedInstance} for the bridge tests; only the id is used. */
    private static final class StubRecommendedInstance extends RecommendedInstance {
        private static final long serialVersionUID = 1L;

        StubRecommendedInstance(String id) {
            super("stub", id);
        }

        @Override
        public ImmutableList<NounMapping> getNameMappings() {
            return Lists.immutable.empty();
        }

        @Override
        public ImmutableList<NounMapping> getTypeMappings() {
            return Lists.immutable.empty();
        }

        @Override
        public double getProbability() {
            return 0;
        }

        @Override
        public void addProbability(Claimant claimant, double probability) {
            // not needed
        }

        @Override
        public void addMappings(ImmutableList<NounMapping> nameMapping, ImmutableList<NounMapping> typeMapping) {
            // not needed
        }

        @Override
        public void addName(NounMapping nameMapping) {
            // not needed
        }

        @Override
        public void addType(NounMapping typeMapping) {
            // not needed
        }

        @Override
        public String getType() {
            return "stub";
        }

        @Override
        public String getName() {
            return "stub";
        }

        @Override
        public void onNounMappingDeletion(NounMapping nounMapping, NounMapping replacement) {
            // not needed
        }

        @Override
        public void setMetamodel(Metamodel metamodel) {
            // not needed
        }
    }
}
