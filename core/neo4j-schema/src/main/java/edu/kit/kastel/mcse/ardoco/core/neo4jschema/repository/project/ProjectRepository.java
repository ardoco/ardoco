/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.project;

import java.util.Optional;

import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.project.ProjectNode;

/**
 * Spring Data repository for project nodes; finds a project by its name and checks whether one exists.
 */
@Repository
public interface ProjectRepository extends Neo4jRepository<ProjectNode, String> {

    Optional<ProjectNode> findByProjectName(String projectName);

    boolean existsByProjectName(String projectName);
}
