/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import edu.kit.kastel.mcse.ardoco.core.tests.architecture.BasicArchitectureTest;

/**
 * Checks the basic architecture rules of ArDoCo and the rules of this module on the production classes of this module and of the core, trace link
 * recovery and inconsistency detection modules it uses. The layer rules of the pipeline stages do not apply here, because this module stores the data of every
 * stage and therefore depends on all of them.
 * <p>
 * The Spring Data repositories are exempt from {@link BasicArchitectureTest#preferEclipseCollections}, because Spring Data defines the collection types
 * of their methods. The exemption is the pattern in {@code archunit_ignore_patterns.txt} in the test resources of this module, which ArchUnit reads
 * from the class path; it matches only that rule's messages about the repository package.
 */
@AnalyzeClasses(packages = { "edu.kit.kastel.mcse.ardoco.core", "edu.kit.kastel.mcse.ardoco.id",
        "edu.kit.kastel.mcse.ardoco.tlr" }, importOptions = ImportOption.DoNotIncludeTests.class)
class Neo4jSchemaArchitectureTest extends BasicArchitectureTest {

    private static final String MODULE = "edu.kit.kastel.mcse.ardoco.core.neo4jschema..";

    @ArchTest
    static final ArchRule moduleIsOnlyFoundThroughTheServiceLoader = noClasses().that()
            .resideOutsideOfPackage(MODULE)
            .should()
            .dependOnClassesThat()
            .resideInAPackage(MODULE)
            .because("the other modules reach the knowledge graph only through the PersistenceBridge, which finds the handler with the ServiceLoader");

    @ArchTest
    static final ArchRule entitiesDoNotUseTheLayersAboveThem = noClasses().that()
            .resideInAPackage("..neo4jschema.entities..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..neo4jschema.service..", "..neo4jschema.repository..", "..neo4jschema.mapper..")
            .because("the entities only describe the nodes and relationships of the graph");

    @ArchTest
    static final ArchRule moduleDoesNotUseTheExecutionOrTheTraceLinkStages = noClasses().that()
            .resideInAPackage(MODULE)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..execution..", "edu.kit.kastel.mcse.ardoco.tlr..")
            .because("the module stores the data types of the common API and must not depend on how a run or a stage produces them");
}
