/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import static edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ArchitectureModelEqualityHelper.assertArchitectureModelsEqual;
import static edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.CodeModelEqualityHelper.assertCodeModelsEqual;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelStates;
import edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceBridge;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.Neo4jPersistenceHandler;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.uml.UmlExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.CodeExtractor;

/**
 * Regression for the {@link ModelStates} reload policy: saving a model to the knowledge graph keeps the in-memory instance, and {@code getModel} returns
 * that instance instead of reloading the model from Neo4j, so a save never shrinks the in-memory graph.
 */
class ModelStatesPersistenceTest extends AbstractPersistenceTest {

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    @Test
    @DisplayName("ModelStates addModel then getModel does not shrink endpoint count")
    void testAddModelThenGetModelPreservesEndpoints() {
        PersistenceBridge.setHandler(persistenceHandler);
        PersistenceBridge.getInstance().applyConfiguration(getConfigsWithNeo4jStorage());

        UmlExtractor extractor = new UmlExtractor(this.inputModelArchitectureUml, Metamodel.ARCHITECTURE_WITH_COMPONENTS);
        ArchitectureModel original = extractor.extractModel();
        int endpointsBefore = original.getEndpoints().size();
        int contentBefore = original.getContent().size();
        Assertions.assertTrue(endpointsBefore > 0);

        ModelStates modelStates = new ModelStates();
        modelStates.addModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS, original);

        ArchitectureModel afterGet = (ArchitectureModel) modelStates.getModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS);
        Assertions.assertSame(original, afterGet, "getModel must return the in-memory instance, not reload from Neo4j");
        Assertions.assertEquals(endpointsBefore, afterGet.getEndpoints().size(), "getModel after save must not replace in-memory model with a smaller graph");
        Assertions.assertEquals(contentBefore, afterGet.getContent().size());
        assertArchitectureModelsEqual(original, afterGet);

        pauseForNeo4jInspection();
    }

    @Test
    @DisplayName("saveModel round-trips the architecture model losslessly through Neo4j")
    void testSaveModelRoundTripsArchitectureModel() {
        PersistenceBridge.setHandler(persistenceHandler);
        PersistenceBridge.getInstance().applyConfiguration(getConfigsWithNeo4jStorage());

        UmlExtractor extractor = new UmlExtractor(this.inputModelArchitectureUml, Metamodel.ARCHITECTURE_WITH_COMPONENTS);
        ArchitectureModel original = extractor.extractModel();
        persistenceHandler.saveModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS, original);

        ArchitectureModel loaded = (ArchitectureModel) persistenceHandler.loadModel(Metamodel.ARCHITECTURE_WITH_COMPONENTS);
        assertArchitectureModelsEqual(original, loaded);

        pauseForNeo4jInspection();
    }

    @Test
    @DisplayName("saveModel round-trips the code model losslessly through Neo4j")
    void testSaveModelRoundTripsCodeModel() {
        PersistenceBridge.setHandler(persistenceHandler);
        PersistenceBridge.getInstance().applyConfiguration(getConfigsWithNeo4jStorage());

        CodeModel original = CodeExtractor.readInCodeModel(codeConfiguration.code(), Metamodel.CODE_WITH_COMPILATION_UNITS);
        persistenceHandler.saveModel(Metamodel.CODE_WITH_COMPILATION_UNITS, original);

        CodeModel loaded = (CodeModel) persistenceHandler.loadModel(Metamodel.CODE_WITH_COMPILATION_UNITS);
        assertCodeModelsEqual(original, loaded);
        Assertions.assertEquals(0, countModelItemsMissingTraceableLabel(), "CodeItem nodes persisted with the code model must also be labeled Traceable");

        pauseForNeo4jInspection();
    }
}
