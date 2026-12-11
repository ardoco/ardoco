/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.entities.project;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * Project metadata of a run: the project name and the raw input text, one node per project name.
 */
@Node("Project")
public class ProjectNode {

    @Id
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String projectName;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String inputText;

    public ProjectNode() {
    }

    public ProjectNode(String projectName, String inputText) {
        this.projectName = projectName;
        this.inputText = inputText;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getInputText() {
        return inputText;
    }

    public void setInputText(String inputText) {
        this.inputText = inputText;
    }
}
