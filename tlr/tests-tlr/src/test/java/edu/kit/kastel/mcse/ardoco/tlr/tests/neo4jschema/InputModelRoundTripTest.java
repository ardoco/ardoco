/* Licensed under MIT 2026. */
package edu.kit.kastel.mcse.ardoco.tlr.tests.neo4jschema;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

import edu.kit.kastel.mcse.ardoco.core.api.InputTextData;
import edu.kit.kastel.mcse.ardoco.core.api.models.ArchitectureModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.CodeModel;
import edu.kit.kastel.mcse.ardoco.core.api.models.Metamodel;
import edu.kit.kastel.mcse.ardoco.core.api.models.ModelFormat;
import edu.kit.kastel.mcse.ardoco.core.api.models.architecture.ArchitectureItem;
import edu.kit.kastel.mcse.ardoco.core.api.models.code.CodeItem;
import edu.kit.kastel.mcse.ardoco.core.api.text.Phrase;
import edu.kit.kastel.mcse.ardoco.core.api.text.SimpleText;
import edu.kit.kastel.mcse.ardoco.core.api.text.Text;
import edu.kit.kastel.mcse.ardoco.core.api.text.Word;
import edu.kit.kastel.mcse.ardoco.core.common.JsonHandling;
import edu.kit.kastel.mcse.ardoco.core.common.util.CommonUtilities;
import edu.kit.kastel.mcse.ardoco.core.common.util.DataRepositoryHelper;
import edu.kit.kastel.mcse.ardoco.core.data.DataRepository;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.Neo4jPersistenceHandler;
import edu.kit.kastel.mcse.ardoco.core.neo4jschema.util.models.ModelJson;
import edu.kit.kastel.mcse.ardoco.core.tests.eval.EvaluationProject;
import edu.kit.kastel.mcse.ardoco.core.textproviderjson.converter.ObjectToDtoConverter;
import edu.kit.kastel.mcse.ardoco.core.textproviderjson.dto.TextDto;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.ArchitectureExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.pcm.PcmExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.architecture.uml.UmlExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.models.connectors.generators.code.CodeExtractor;
import edu.kit.kastel.mcse.ardoco.tlr.text.providers.informants.corenlp.CoreNLPProvider;
import edu.kit.kastel.mcse.ardoco.tlr.text.providers.informants.simple.SimpleTextImpl;

/**
 * Saves the evaluation inputs into the graph, reads them back and compares the result with the input, so that every field ArDoCo keeps of a code model,
 * an architecture model and a text survives the graph. The models are compared as the JSON trees of ArDoCo's own serialization, which also covers fields
 * added to the model classes later. The code and architecture cases run by default; the text cases need CoreNLP and run only with
 * {@code -Dardoco.tests.inputRoundTrip.text=true}.
 */
class InputModelRoundTripTest extends AbstractPersistenceTest {

    private static final String TEXT_PROPERTY = "ardoco.tests.inputRoundTrip.text";

    private static final List<EvaluationProject> PROJECTS_WITH_ARCHITECTURE = List.of(EvaluationProject.MEDIASTORE, EvaluationProject.TEASTORE,
            EvaluationProject.TEAMMATES, EvaluationProject.BIGBLUEBUTTON, EvaluationProject.JABREF);

    private static final List<Metamodel> CODE_METAMODELS = List.of(Metamodel.CODE_WITH_COMPILATION_UNITS, Metamodel.CODE_WITH_COMPILATION_UNITS_AND_PACKAGES);

    private static final List<Metamodel> ARCHITECTURE_METAMODELS = List.of(Metamodel.ARCHITECTURE_WITH_COMPONENTS_AND_INTERFACES,
            Metamodel.ARCHITECTURE_WITH_COMPONENTS);

    @Autowired
    private Neo4jPersistenceHandler persistenceHandler;

    static Stream<Arguments> codeCases() {
        List<EvaluationProject> projects = new ArrayList<>(PROJECTS_WITH_ARCHITECTURE);
        // ZenGarden is the only evaluation code model with code assemblies.
        projects.add(EvaluationProject.ZENGARDEN);
        List<Arguments> cases = new ArrayList<>();
        for (EvaluationProject project : projects) {
            for (Metamodel metamodel : CODE_METAMODELS) {
                cases.add(Arguments.of(project, metamodel));
            }
        }
        return cases.stream();
    }

    static Stream<Arguments> architectureCases() {
        List<Arguments> cases = new ArrayList<>();
        for (EvaluationProject project : PROJECTS_WITH_ARCHITECTURE) {
            for (ModelFormat format : List.of(ModelFormat.PCM, ModelFormat.UML)) {
                for (Metamodel metamodel : ARCHITECTURE_METAMODELS) {
                    cases.add(Arguments.of(project, format, metamodel));
                }
            }
        }
        return cases.stream();
    }

    static Stream<EvaluationProject> textCases() {
        return PROJECTS_WITH_ARCHITECTURE.stream();
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("codeCases")
    void codeModelRoundTrip(EvaluationProject project, Metamodel metamodel) {
        CodeModel original = CodeExtractor.readInCodeModel(project.getCodeModelFromResources(), metamodel);
        Assertions.assertNotNull(original);
        persistenceHandler.saveModel(metamodel, original);

        CodeModel loaded = (CodeModel) persistenceHandler.loadModel(metamodel);

        Assertions.assertNotNull(loaded);
        Assertions.assertEquals(original.getMetamodel(), loaded.getMetamodel());
        Assertions.assertNull(ModelJson.firstDifference(ModelJson.codeModelTree(original), ModelJson.codeModelTree(loaded)));
        SortedMap<String, CodeItem> originalItems = original.createCodeModelDto().codeItemRepository().getRepository();
        SortedMap<String, CodeItem> loadedItems = loaded.createCodeModelDto().codeItemRepository().getRepository();
        Assertions.assertEquals(originalItems.keySet(), loadedItems.keySet());
        for (Map.Entry<String, CodeItem> entry : originalItems.entrySet()) {
            Assertions.assertEquals(entry.getValue(), loadedItems.get(entry.getKey()), entry.getKey());
        }
    }

    @ParameterizedTest(name = "{0} {1} {2}")
    @MethodSource("architectureCases")
    void architectureModelRoundTrip(EvaluationProject project, ModelFormat format, Metamodel metamodel) {
        String path = project.getArchitectureModel(format).getAbsolutePath();
        ArchitectureExtractor extractor = format == ModelFormat.PCM ? new PcmExtractor(path, metamodel) : new UmlExtractor(path, metamodel);
        ArchitectureModel original = extractor.extractModel();
        persistenceHandler.saveModel(metamodel, original);

        ArchitectureModel loaded = (ArchitectureModel) persistenceHandler.loadModel(metamodel);

        Assertions.assertNotNull(loaded);
        Assertions.assertEquals(original.getMetamodel(), loaded.getMetamodel());
        Assertions.assertEquals(contentIds(original), contentIds(loaded));
        Assertions.assertNull(ModelJson.firstDifference(ModelJson.architectureModelTree(original), ModelJson.architectureModelTree(loaded)));
    }

    /**
     * Compares the text as the JSON text format of ArDoCo writes it (words with their attributes, dependencies, constituency trees) sentence by sentence,
     * then the neighbours of every word: the previous and next word are the words one position before and after in the whole text.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("textCases")
    @EnabledIfSystemProperty(named = TEXT_PROPERTY, matches = "true")
    void textRoundTrip(EvaluationProject project) throws Exception {
        File textFile = project.getTextFile();
        DataRepository dataRepository = new DataRepository();
        DataRepositoryHelper.putInputText(dataRepository, CommonUtilities.readInputText(textFile));
        Text original = new CoreNLPProvider(dataRepository).getAnnotatedText();
        persistenceHandler.savePreprocessedText(original, InputTextData.ID);

        Text loaded = persistenceHandler.loadPreprocessedText(InputTextData.ID);

        Assertions.assertNotNull(loaded);
        ObjectToDtoConverter converter = new ObjectToDtoConverter();
        TextDto originalDto = converter.convertTextToDTO(original);
        TextDto loadedDto = converter.convertTextToDTO(loaded);
        var objectMapper = JsonHandling.createObjectMapper();
        Assertions.assertNull(ModelJson.firstDifference(objectMapper.valueToTree(originalDto), objectMapper.valueToTree(loadedDto)));
        Assertions.assertEquals(originalDto, loadedDto);
        assertNeighboursByPosition(loaded);
        assertPhrasesAsOriginal(original, loaded);

        SimpleText simpleOriginal = new SimpleTextImpl(CommonUtilities.readInputText(textFile));
        persistenceHandler.saveSimpleText(simpleOriginal, project.name());
        SimpleText simpleLoaded = persistenceHandler.loadSimpleText(project.name());
        Assertions.assertNotNull(simpleLoaded);
        Assertions.assertEquals(simpleOriginal.getText(), simpleLoaded.getText());
        Assertions.assertEquals(simpleOriginal.getLines(), simpleLoaded.getLines());
    }

    private static void assertNeighboursByPosition(Text text) {
        List<Word> words = text.words().toList();
        for (int i = 0; i < words.size(); i++) {
            Word word = words.get(i);
            Assertions.assertEquals(i, word.getPosition());
            Word previous = word.getPreWord();
            Word next = word.getNextWord();
            Assertions.assertEquals(i == 0 ? null : i - 1, previous == null ? null : previous.getPosition(), "previous word of word " + i);
            Assertions.assertEquals(i == words.size() - 1 ? null : i + 1, next == null ? null : next.getPosition(), "next word of word " + i);
        }
    }

    /**
     * Compares the phrases of every sentence as the stages use them: the type and text of each phrase in the order of the sentence, the number of phrases
     * below each phrase, and which phrase is below which.
     */
    private static void assertPhrasesAsOriginal(Text original, Text loaded) {
        Assertions.assertEquals(original.getSentences().size(), loaded.getSentences().size());
        for (int i = 0; i < original.getSentences().size(); i++) {
            List<Phrase> originalPhrases = original.getSentences().get(i).getPhrases().castToList();
            List<Phrase> loadedPhrases = loaded.getSentences().get(i).getPhrases().castToList();
            Assertions.assertEquals(describe(originalPhrases), describe(loadedPhrases), "phrases of sentence " + i);
            Assertions.assertEquals(subphraseCounts(originalPhrases), subphraseCounts(loadedPhrases), "phrases below each phrase of sentence " + i);
            Assertions.assertEquals(subphrasePairs(originalPhrases), subphrasePairs(loadedPhrases), "phrases below other phrases of sentence " + i);
        }
    }

    private static List<String> describe(List<Phrase> phrases) {
        return phrases.stream().map(p -> p.getPhraseType() + " " + p.getText()).toList();
    }

    private static List<Integer> subphraseCounts(List<Phrase> phrases) {
        return phrases.stream().map(p -> p.getSubphrases().size()).toList();
    }

    private static List<String> subphrasePairs(List<Phrase> phrases) {
        List<String> pairs = new ArrayList<>();
        for (int lower = 0; lower < phrases.size(); lower++) {
            for (int upper = 0; upper < phrases.size(); upper++) {
                if (phrases.get(lower).isSubphraseOf(phrases.get(upper))) {
                    pairs.add(lower + " below " + upper);
                }
            }
        }
        return pairs;
    }

    private static List<String> contentIds(ArchitectureModel model) {
        return model.getContent().stream().map(ArchitectureItem::getId).toList();
    }
}
