/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.artemis.informants;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.eclipse.collections.api.factory.Lists;

import edu.kit.kastel.mcse.ardoco.core.api.entity.ModelEntity;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeFile;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntity;
import edu.kit.kastel.mcse.ardoco.core.api.stage.connectiongenerator.artemis.NamedArchitectureEntityOccurrence;
import edu.kit.kastel.mcse.ardoco.core.api.tracelink.TraceLink;
import edu.kit.kastel.mcse.ardoco.core.common.util.DataRepositoryHelper;
import edu.kit.kastel.mcse.ardoco.core.configuration.NoDefaultConfiguration;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.tlr.artemis.strategies.ArtemisNerStrategy;

/**
 * Artemis connection informant that links named architecture entities from the documentation to code-file entities in the code model.
 * <p>
 * The informant compares recognized named architecture entities with code files by matching the entity name against the complete file name. For every matching
 * code file, it creates trace links from all textual occurrences of the named entity to the corresponding code-file entity and records named entities that
 * remain unlinked.
 * </p>
 */
@NoDefaultConfiguration
public class DatafileArtemisConnectionInformant extends ArtemisConnectionInformant {

    public DatafileArtemisConnectionInformant(DataRepository dataRepository, ArtemisNerStrategy strategy) {
        super(dataRepository, strategy);
    }

    protected List<CodeFile> getCodeFiles(CodeModelWithCompilationUnits codeModel) {
        return codeModel.getCodeFiles();
    }

    @Override
    protected void process() {
        var state = DataRepositoryHelper.getArtemisConnectionStates(dataRepository).getState(strategy.getTarget());
        var codeModel = (CodeModelWithCompilationUnits) Objects.requireNonNull(DataRepositoryHelper.getModelStatesData(dataRepository)
                .getModel(strategy.getMetamodel()), "Model must be available");
        var datafiles = getCodeFiles(codeModel);

        var namedEntities = state.getNamedEntities();
        var unlinkedNamedEntities = Lists.mutable.withAll(namedEntities);
        List<TraceLink<NamedArchitectureEntityOccurrence, ModelEntity>> traceLinks = new ArrayList<>();

        for (var namedEntity : namedEntities) {
            boolean matched = false;

            for (var datafile : datafiles) {
                if (areSimilar(namedEntity, datafile)) {
                    traceLinks.addAll(createTraceLinks(namedEntity, datafile));
                    matched = true;
                }
            }

            if (matched) {
                unlinkedNamedEntities.remove(namedEntity);
            }
        }

        state.addTraceLinks(Lists.mutable.ofAll(traceLinks));
        state.addUnlinkedNamedEntities(unlinkedNamedEntities);
    }

    private boolean areSimilar(NamedArchitectureEntity namedEntity, CodeFile modelEndpoint) {
        return namedEntity.getName().equalsIgnoreCase(modelEndpoint.getName() + "." + modelEndpoint.getExtension());
    }
}
