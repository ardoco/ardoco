/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.core.neo4jschema.service;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.neo4j.core.Neo4jClient;

import edu.kit.kastel.mcse.ardoco.core.api.entity.Entity;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModelWithComponentsAndInterfaces;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModelWithCompilationUnits;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureComponent;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureInterface;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureMethod;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ClassUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeCompilationUnit;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItemRepository;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.ProgrammingLanguage;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jPhrase;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jSentence;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jText;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.adapter.Neo4jWord;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.ArchitectureModelMapper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.CodeModelMapper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.mapper.DocumentationMapper;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.architecturemodel.ArchitectureModelRepository;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.codemodel.CodeModelRepository;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.repository.documentation.TextNodeRepository;

/**
 * The code, architecture and documentation services write their nodes and relationships in batches. Without a database, a recording
 * {@link Neo4jClient} captures the batches; the tests check that the rows follow the order of the model, so that every run over the same model sends
 * the same batches in the same order.
 */
class PersistenceWriteOrderTest {

    private static final int COUNT = 30;
    private static final int CLASSES_PER_UNIT = 6;

    @Test
    @DisplayName("The code service writes code items in the order of the code item repository and the roots in the order of the model")
    void codeServiceWritesItemsInModelOrder() {
        CodeItemRepository repository = new CodeItemRepository();
        List<CodeCompilationUnit> units = new ArrayList<>();
        List<String> classIds = new ArrayList<>();
        for (int unitIndex = COUNT / CLASSES_PER_UNIT - 1; unitIndex >= 0; unitIndex--) {
            CodeCompilationUnit unit = new CodeCompilationUnit("id_cu_" + unitIndex, repository, "Unit" + unitIndex, new TreeSet<>(), List.of("src"), "java",
                    ProgrammingLanguage.JAVA);
            for (int classIndex = CLASSES_PER_UNIT - 1; classIndex >= 0; classIndex--) {
                String suffix = unitIndex + "_" + classIndex;
                ClassUnit type = new ClassUnit("id_class_" + suffix, repository, "Class" + suffix, new TreeSet<>());
                unit.addContent(type);
                type.setCompilationUnit(unit);
                classIds.add(type.getId());
            }
            units.add(unit);
        }
        List<String> rootIds = units.stream().map(Entity::getId).toList();
        var model = new CodeModelWithCompilationUnits(new CodeModel.CodeModelDto("code_model", repository, rootIds, List.of()));
        RecordingClient recorder = new RecordingClient(statement -> List.of());

        new CodePersistenceService(Mockito.mock(CodeModelRepository.class), new CodeModelMapper(), recorder.client()).saveCodeModel(model);

        List<CodeCompilationUnit> unitsInRepositoryOrder = units.stream().sorted((first, second) -> first.getId().compareTo(second.getId())).toList();
        Assertions.assertEquals(sorted(classIds), recorder.boundRowValues("CREATE (n:ClassUnit:", "items", "ardocoId"));
        Assertions.assertEquals(sorted(rootIds), recorder.boundRowValues("CREATE (n:CodeCompilationUnit:", "items", "ardocoId"));
        Assertions.assertEquals(sorted(Stream.concat(rootIds.stream(), classIds.stream()).toList()), recorder.boundElements("[:HAS_REPOSITORY_ITEM]",
                "itemIds"));
        Assertions.assertEquals(rootIds, recorder.boundElements("[:CONTAINS_CODE_ROOT]", "itemIds"));
        Assertions.assertEquals(unitsInRepositoryOrder.stream().flatMap(unit -> unit.getContent().stream().map(item -> unit.getId())).toList(), recorder
                .boundRowValues("[:CONTAINS_CODE_ITEM]", "edges", "sourceId"));
        Assertions.assertEquals(unitsInRepositoryOrder.stream().flatMap(unit -> unit.getContent().stream().map(Entity::getId)).toList(), recorder
                .boundRowValues("[:CONTAINS_CODE_ITEM]", "edges", "targetId"));
    }

    @Test
    @DisplayName("The architecture service writes components in the order of the model and interfaces and methods in the order they are reached")
    void architectureServiceWritesItemsInModelOrder() {
        List<ArchitectureItem> content = new ArrayList<>();
        for (int index = COUNT - 1; index >= 0; index--) {
            var method = new ArchitectureMethod("method" + index, "id_m_" + index);
            var providedInterface = new ArchitectureInterface("Interface" + index, "id_i_" + index, new TreeSet<>(List.of(method)));
            content.add(new ArchitectureComponent("Component" + index, "id_c_" + index, new TreeSet<>(), new TreeSet<>(List.of(providedInterface)),
                    new TreeSet<>(), "Component"));
        }
        var model = new ArchitectureModelWithComponentsAndInterfaces("arch_model", content);
        RecordingClient recorder = new RecordingClient(statement -> List.of());

        new ArchitecturePersistenceService(Mockito.mock(ArchitectureModelRepository.class), new ArchitectureModelMapper(), recorder.client())
                .saveArchitectureModel(model);

        List<String> componentIds = model.getContent().stream().map(Entity::getId).toList();
        List<String> interfaceIds = componentIds.stream().map(id -> id.replace("id_c_", "id_i_")).toList();
        List<String> methodIds = componentIds.stream().map(id -> id.replace("id_c_", "id_m_")).toList();
        Assertions.assertEquals(componentIds, recorder.boundRowValues("CREATE (n:ArchitectureComponent:", "items", "ardocoId"));
        Assertions.assertEquals(interfaceIds, recorder.boundRowValues("CREATE (n:ArchitectureInterface:", "items", "ardocoId"));
        Assertions.assertEquals(methodIds, recorder.boundRowValues("CREATE (n:ArchitectureMethod:", "items", "ardocoId"));
        Assertions.assertEquals(componentIds, recorder.boundRowValues("[:PROVIDES_INTERFACE]", "edges", "sourceId"));
        Assertions.assertEquals(interfaceIds, recorder.boundRowValues("[:HAS_METHOD]", "edges", "sourceId"));
    }

    @Test
    @DisplayName("The documentation service writes phrases in sentence order, each phrase before the phrases below it")
    void documentationServiceWritesPhrasesInTextOrder() {
        List<Neo4jSentence> sentences = new ArrayList<>();
        List<String> rootTexts = new ArrayList<>();
        List<String> phraseTextsInOrder = new ArrayList<>();
        for (int index = 0; index < COUNT; index++) {
            Neo4jSentence sentence = new Neo4jSentence(index, "Sentence " + index + ".");
            Neo4jWord first = new Neo4jWord(2 * index, "first" + index, "first", "NN", sentence);
            Neo4jWord second = new Neo4jWord(2 * index + 1, "second" + index, "second", "NN", sentence);
            first.setNextWord(second);
            second.setPreWord(first);
            Neo4jPhrase child = new Neo4jPhrase("child " + index, "NP", sentence, List.of(second), List.of());
            Neo4jPhrase root = new Neo4jPhrase("root " + index, "NP", sentence, List.of(first, second), List.of(child));
            sentence.setWords(List.of(first, second));
            sentence.setPhrases(List.of(root));
            sentences.add(sentence);
            rootTexts.add(root.getText());
            phraseTextsInOrder.add(root.getText());
            phraseTextsInOrder.add(child.getText());
        }
        RecordingClient recorder = new RecordingClient(statement -> List.of());

        new DocumentationPersistenceService(Mockito.mock(TextNodeRepository.class), new DocumentationMapper(), recorder.client()).savePreprocessedText(
                new Neo4jText(sentences), "document");

        List<Object> phraseIds = recorder.boundRowValues("CREATE (n:Phrase)", "items", "id");
        List<Object> phraseTexts = recorder.boundRowValues("CREATE (n:Phrase)", "items", "text");
        Assertions.assertEquals(phraseTextsInOrder, phraseTexts);
        Assertions.assertEquals(rootTexts, recorder.boundRowValues("[:HAS_CHILD_PHRASE]", "edges", "fromId")
                .stream()
                .map(id -> phraseTexts.get(phraseIds.indexOf(id)))
                .toList());
    }

    private static List<String> sorted(List<String> ids) {
        return ids.stream().sorted().toList();
    }
}
