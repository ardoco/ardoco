/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * With container reuse switched on, the Testcontainers database can still hold the nodes of a test JVM that was stopped before its clean-up ran. In
 * container mode the set-up of a persistence test starts from an empty database, so such nodes cannot make a later test or run refuse to start.
 */
class ReusedContainerStartsEmptyTest extends AbstractPersistenceTest {

    @Test
    @DisplayName("In container mode the set-up deletes the nodes an earlier test JVM left behind")
    void setUpStartsFromAnEmptyDatabase() {
        Assumptions.assumeFalse("local".equalsIgnoreCase(System.getProperty(TEST_DATABASE_PROPERTY, "container")), "container mode only");
        neo4jClient.query("CREATE (:ForeignTestNode {name: 'left behind by a stopped test JVM'})").run();

        setUp();

        Assertions.assertEquals(0L, neo4jClient.query("MATCH (n) RETURN count(n) AS c").fetchAs(Long.class).one().orElseThrow());
    }
}
