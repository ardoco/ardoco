/* Licensed under MIT 2026. */
package io.github.ardoco.core.neo4jschema.entities.runmetadata;

import org.jspecify.annotations.Nullable;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

@Node("RunMetadata")
public class RunMetadataNode {

    @Id
    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String projectName;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String startTimestamp;

    private @Nullable String finishTimestamp;

    @SuppressWarnings("NullAway.Init") // set by Spring Data Neo4j when it loads the node
    private String configurationJson;

    public RunMetadataNode() {
    }

    public RunMetadataNode(String projectName, String startTimestamp, String configurationJson) {
        this.projectName = projectName;
        this.startTimestamp = startTimestamp;
        this.configurationJson = configurationJson;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getStartTimestamp() {
        return startTimestamp;
    }

    public void setStartTimestamp(String startTimestamp) {
        this.startTimestamp = startTimestamp;
    }

    public @Nullable String getFinishTimestamp() {
        return finishTimestamp;
    }

    public void setFinishTimestamp(@Nullable String finishTimestamp) {
        this.finishTimestamp = finishTimestamp;
    }

    public String getConfigurationJson() {
        return configurationJson;
    }

    public void setConfigurationJson(String configurationJson) {
        this.configurationJson = configurationJson;
    }
}
