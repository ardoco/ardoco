/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.kit.kastel.mcse.ardoco.core.neo4jschema.entities.runmetadata.RunMetadataNode;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.runmetadata.RunMetadataRepository;

/**
 * Writes the run metadata of a project: the start timestamp and the run configuration when the run starts, and the finish timestamp when it ends.
 */
@Service
public class RunMetadataPersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(RunMetadataPersistenceService.class);

    private final RunMetadataRepository repository;

    public RunMetadataPersistenceService(RunMetadataRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void saveRunMetadataStart(String projectName, String startTimestamp, String configurationJson) {
        RunMetadataNode node = new RunMetadataNode(projectName, startTimestamp, configurationJson);
        repository.save(node);
        logger.debug("Saved run metadata start for {}", projectName);
    }

    @Transactional
    public void saveRunMetadataFinish(String projectName, String finishTimestamp) {
        repository.findById(projectName).ifPresent(node -> {
            node.setFinishTimestamp(finishTimestamp);
            repository.save(node);
        });
        logger.debug("Saved run metadata finish for {}", projectName);
    }
}
