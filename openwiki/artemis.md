---
type: "Reference"
title: "ArTEMiS — NER-based Traceability Stage Family"
description: "The ArTEMiS stage family (ArtemisPreprocessing, ArtemisNer, ArtemisConnectionGenerator), the ArtemisNerStrategy contract and its concrete strategies, the per-target ArtemisConnectionStates model, the runners that compose the stages, and the trace-link and inconsistency consumers that reuse them."
tags: [tlr, artemis, ner, llm, traceability, connection-generator, pipeline, state-model]
verified:
  - by: openwiki/0.11.0
    at: 2026-12-21T13:41:17.978Z
sources:
  - id: openwiki-source-6cf9904c086606cdfcb39482
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/ArtemisConnectionState.java
  - id: openwiki-source-86e495cdac7d4c6d4689bac0
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/ArtemisConnectionStates.java
  - id: openwiki-source-058fa35a53fcea51698d015a
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/ArtemisTarget.java
  - id: openwiki-source-94e54a7eeebdc254f3de2d86
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/NamedArchitectureEntity.java
  - id: openwiki-source-fa701c2faf9efb979482cdd6
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/NamedArchitectureEntityOccurrence.java
  - id: openwiki-source-0aecfb53188e628e371e705e
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/NamedArchitectureEntityToModelTraceLink.java
  - id: openwiki-source-a8e9bdea6df0265b48d802e2
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/inconsistency/ArtemisInconsistencyStates.java
  - id: openwiki-source-40e60840fc9b947cebb8bca1
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/common/util/DataRepositoryHelper.java
  - id: openwiki-source-46076f2b227dff6775e63f89
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/common/util/Environment.java
  - id: openwiki-source-13ebb2510c2d8121feac3105
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/data/Confidence.java
  - id: openwiki-source-0624f388f60369144b9280ca
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/pipeline/AbstractExecutionStage.java
  - id: openwiki-source-dd97853baf4c607d2f3a7830
    resource: repo://core/framework/common/src/test/java/edu/kit/kastel/mcse/ardoco/core/data/ConfidenceAggregationOrderTest.java
  - id: openwiki-source-8f2cbd785da2e942360a1e76
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/model/NamedEntity.java
  - id: openwiki-source-ccc36d51e208cafae59c8b29
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/NamedEntityRecognizer.java
  - id: openwiki-source-1b371eebc18aac95d889892c
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/TwoPartPrompt.java
  - id: openwiki-source-47920583ad38b6d3aa8a630c
    resource: repo://core/pipeline-core/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/output/ArdocoResult.java
  - id: openwiki-source-175735bbae2438702256767b
    resource: repo://inconsistency-detection/pipeline-id/src/main/java/edu/kit/kastel/mcse/ardoco/id/execution/runner/ArchitecturalStylePatternInconsistencyDetection.java
  - id: openwiki-source-febe4429135101c0f952e2c2
    resource: repo://inconsistency-detection/pipeline-id/src/main/java/edu/kit/kastel/mcse/ardoco/id/execution/runner/ArtemisInconsistencyDetection.java
  - id: openwiki-source-f4cfb62c5a18a88ca09b883c
    resource: repo://inconsistency-detection/pipeline-id/src/main/java/edu/kit/kastel/mcse/ardoco/id/execution/runner/ProgrammingLanguageInconsistencyDetection.java
  - id: openwiki-source-7000d585453bc20767937df4
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ArchitecturalStylePatternNerStrategy.java
  - id: openwiki-source-95f102bbbec3b57083f1caaf
    resource: repo://inconsistency-detection/stages-id/artemis-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/agents/ArtemisInconsistencyAgent.java
  - id: openwiki-source-b1931eb454663e6ef979f5a5
    resource: repo://inconsistency-detection/stages-id/artemis-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ArtemisInconsistencyChecker.java
  - id: openwiki-source-71717fa89f65caa5782aea20
    resource: repo://inconsistency-detection/stages-id/artemis-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/ArtemisMeatInconsistencyInformant.java
  - id: openwiki-source-0546793c8db53db262e44388
    resource: repo://inconsistency-detection/stages-id/artemis-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/ArtemisTeamInconsistencyInformant.java
  - id: openwiki-source-af23797106a860b4f63601d3
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/AbstractProgrammingLanguageInconsistencyInformant.java
  - id: openwiki-source-945aa30ab4cfbe289305fd43
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/CodeModelProgrammingLanguageInconsistencyInformant.java
  - id: openwiki-source-e1153af376afd79d9781ec38
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ProgrammingLanguageNerStrategy.java
  - id: openwiki-source-0d4edadeea54c0317699ad03
    resource: repo://inconsistency-detection/tests-inconsistency/src/test/java/edu/kit/kastel/mcse/ardoco/id/tests/integration/inconsistencyhelper/artemis/HoldbackClassArtemisConnectionInformant.java
  - id: openwiki-source-da67a2c4e771b9f183f2f547
    resource: repo://inconsistency-detection/tests-inconsistency/src/test/java/edu/kit/kastel/mcse/ardoco/id/tests/integration/inconsistencyhelper/artemis/HoldBackComponentArtemisNerStrategy.java
  - id: openwiki-source-37c52c86ac883ae23eab08b2
    resource: repo://inconsistency-detection/tests-inconsistency/src/test/java/edu/kit/kastel/mcse/ardoco/id/tests/integration/inconsistencyhelper/artemis/runproducer/ArtemisInconsistencyRunSupport.java
  - id: openwiki-source-2355f81d7cf522f8dbdaabd4
    resource: repo://pom.xml
  - id: openwiki-source-05268939a714aa11095abad9
    resource: repo://sample.env
  - id: openwiki-source-58fde56953e283ce09c02d19
    resource: repo://tlr/pipeline-tlr/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/execution/Artemis.java
  - id: openwiki-source-2bd4599c9ffad1923ee75c57
    resource: repo://tlr/pipeline-tlr/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/execution/ArtemisInExArch.java
  - id: openwiki-source-b9e24c1bab5939092a096b29
    resource: repo://tlr/pipeline-tlr/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/execution/ArtemisInTransArC.java
  - id: openwiki-source-14f95013de09a019b48b2ee6
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/agents/ArtemisConnectionAgent.java
  - id: openwiki-source-e2429640231b605fbcd87714
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/agents/ArtemisNerAgent.java
  - id: openwiki-source-943d27e5039e0ac5745e2f6a
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/ArtemisConnectionGenerator.java
  - id: openwiki-source-60114ba58458d2fb1b8bb21c
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/ArtemisNer.java
  - id: openwiki-source-8eb8111bc8fbee10313dd702
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/ArtemisPreprocessing.java
  - id: openwiki-source-e6a11af18d07af19ac0ed272
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisConnectionInformant.java
  - id: openwiki-source-c452085c3be8744314c94b28
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisNerInformant.java
  - id: openwiki-source-85503dccb292aba774dd44e4
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ClassArtemisConnectionInformant.java
  - id: openwiki-source-758a3b53205782c457d7dff3
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ComponentArtemisConnectionInformant.java
  - id: openwiki-source-38acd246c7692746e780bdca
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/DatafileArtemisConnectionInformant.java
  - id: openwiki-source-68c73154da8aa5a45de0aa70
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/states/ArtemisConnectionStateImpl.java
  - id: openwiki-source-88e1ac82ddf68e30f755484f
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/states/ArtemisConnectionStatesImpl.java
  - id: openwiki-source-3db4b953fa4c9dbe8b88791b
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ArtemisNerStrategy.java
  - id: openwiki-source-8d37d254f501bda19e83b9c8
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ClassArtemisNerStrategy.java
  - id: openwiki-source-08efc3c29769fcff609df5d7
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ComponentArtemisNerStrategy.java
  - id: openwiki-source-b3fa3d9cd50a9d7703b390b4
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/DatafileArtemisNerStrategy.java
  - id: openwiki-source-db9e7c4d6348537d2dab4db6
    resource: repo://tlr/stages-tlr/artemis/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisConnectionInformantTest.java
  - id: openwiki-source-f2336e735ad5982c140bb838
    resource: repo://tlr/stages-tlr/code-traceability/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/codetraceability/informants/TraceLinkCombiner.java
  - id: openwiki-source-4bb5c117e90fceb82cb69f02
    resource: repo://tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LlmCache.java
  - id: openwiki-source-82abacbda65ba84b59c05bbd
    resource: repo://tlr/tests-tlr/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/tests/integration/ArtemisInExArchIT.java
  - id: openwiki-source-beb18ecda062904e345893cd
    resource: repo://tlr/tests-tlr/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/tests/integration/ArtemisIT.java
  - id: openwiki-source-0b4b3f2bf6278206067dfd82
    resource: repo://tlr/tests-tlr/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/tests/integration/evaluation/AbstractArtemisEvaluation.java
generated: { by: "openwiki/0.11.0", at: "2026-12-21T13:41:17.978Z" }
---

# ArTEMiS — NER-based Traceability Stage Family

ArTEMiS (*Architecture Traceability with Entity Matching via Semantic inference*) hunts trace links by using an LLM for named entity recognition (NER) over the software architecture documentation (SAD) and by matching the recognized named architecture entities against model entities with name similarity and embedding similarity. The stage family lives in `tlr/stages-tlr/artemis` and consists of three `AbstractExecutionStage` subclasses:

1. **`ArtemisPreprocessing`** — produces the simple text and the models the later stages read.
2. **`ArtemisNer`** — one NER agent per strategy; recognizes entities and fills the per-target connection states.
3. **`ArtemisConnectionGenerator`** — one connection agent per strategy; matches recognized entities against model endpoints and writes trace links.

The stage family is intentionally *strategy-driven*: the `List<ArtemisNerStrategy>` passed to the stage constructors decides which entity families (components, classes, datafiles, programming languages, architectural patterns) participate. The same stages are reused by the traceability runners (`Artemis`, `ArtemisInExArch`, `ArtemisInTransArC`) and by the inconsistency-detection runners, which is why the strategies and the state API live at the boundary between the TLR and ID modules. Approach-level comparisons belong to [TLR Approaches](tlr-approaches.md); the underlying recognizer library is documented on [NAER Library](naer-library.md); shared LLM plumbing (chat models, cache, environment) is documented on [LLM Integration](llm-integration.md).

## Stage composition

```mermaid
flowchart TD
    RUNNER["Runner setUp wires the stages in order"] --> PRE["ArtemisPreprocessing"]
    PRE --> A1["SimpleTextPreprocessingAgent"]
    PRE --> A2["ModelProviderAgent"]
    PRE --> NER["ArtemisNer"]
    STRATS["ArtemisNerStrategy list"] -->|"one ArtemisNerAgent with one ArtemisNerInformant per strategy"| NER
    STRATS -->|"one ArtemisConnectionAgent per strategy"| CONN["ArtemisConnectionGenerator"]
    NER --> CONN
    CONN --> DISPATCH["ArtemisConnectionAgent dispatches by NamedEntityType"]
    DISPATCH --> INF["Component or Class or Datafile connection informant"]
    CONN --> CHECK["ArtemisInconsistencyChecker in the ID runner"]
    CHECK --> IDAGENTS["TEAM agent per strategy and MEAT agent for COMPONENT"]
```

*Pipeline composition: the strategy list shapes the NER and connection stages (one agent each), while preprocessing is fixed; the ID runner appends the inconsistency checker.*

**`ArtemisPreprocessing`** bundles exactly two agents: `SimpleTextPreprocessingAgent` (wraps `SimpleTextProvider`, which stores the raw input string as line-oriented `SimpleText`/`SimplePreprocessingData` without NLP annotation) and `ModelProviderAgent`, whose `ArchitectureConfiguration` and `CodeConfiguration` are both nullable. Its `initializeState()` is empty. This stage exists so the simple text and the models exist before the NER and connection stages read them.

**`ArtemisNer`** takes a `DataRepository`, a `LargeLanguageModel`, and the strategy list in its constructor and immediately builds one `ArtemisNerAgent` per strategy; each agent holds exactly one `ArtemisNerInformant`. `initializeState()` owns the shared state: if no `ArtemisConnectionStates` data exists yet it builds an `ArtemisConnectionStatesImpl` with one empty per-target state per strategy; if the container already exists it calls `getState(strategy.getTarget())` for every strategy, so missing per-target states are lazily created by the container's `computeIfAbsent`.

**`ArtemisConnectionGenerator`** takes only the `DataRepository` and the strategy list and builds one `ArtemisConnectionAgent` per strategy. Its `initializeState()` is deliberately empty because `ArtemisNer` already created the states.

Execution order is the `addPipelineStep` order chosen by each runner; every stage exposes a static `get(additionalConfigs, ...)` factory that applies the additional configuration before returning the stage. `AbstractExecutionStage.preparePipelineSteps()` calls `initializeState()` and then registers the agents whose ids are still present in the `@Configurable` `enabledAgents` list, so any stage can disable individual agents via configuration.

## The `ArtemisNerStrategy` contract

`ArtemisNerStrategy` pairs a NAER `NamedEntityType` with a `Metamodel` and provides the NER prompt. The interface defines:

- `createPrompt(DataRepository)` — builds the prompt for the strategy's entity type; may use repository data (e.g., model contents) as grounding.
- `getMetamodel()` — the metamodel whose model entities the recognized entities are matched against.
- `getNamedEntityType()` — the NAER entity type to recognize (the `NamedEntityType` enum lives in the `naer` module and currently enumerates `COMPONENT`, `INTERFACE`, `CLASS`, `DATAFILE`, `PROGRAMMING_LANGUAGE`, `ARCHITECTURAL_PATTERN`).
- `getTarget()` — default method returning `new ArtemisTarget(getMetamodel(), getNamedEntityType())`; the target is how later stages address the per-strategy state.
- `getId()` — default method returning `<ENTITY_TYPE>Artemis` (e.g. `COMPONENTArtemis`); this id prefixes the agent and informant names (`...NerAgent`, `...NerInformant`, `...ConnectionAgent`, `...ConnectionInformant`).
- `readPromptResource(String)` — reads a classpath resource below `PROMPT_RESOURCE_ROOT = "/artemis/prompts/"`. A missing resource surfaces as a `NullPointerException` (the stream lookup is wrapped in `Objects.requireNonNull`), while I/O failures raise an `IllegalStateException`.

### Shipped strategies

| Strategy | Module | `NamedEntityType` | `Metamodel` | Prompt resources |
|----------|--------|-------------------|-------------|------------------|
| `ComponentArtemisNerStrategy` | `tlr/stages-tlr/artemis` | `COMPONENT` | `ARCHITECTURE_WITH_COMPONENTS` | `component-task-prompt.txt` + `component-formatting-prompt.txt` |
| `ClassArtemisNerStrategy` | `tlr/stages-tlr/artemis` | `CLASS` | `CODE_WITH_COMPILATION_UNITS` | `class-task-prompt.txt` + `class-formatting-prompt.txt` |
| `DatafileArtemisNerStrategy` | `tlr/stages-tlr/artemis` | `DATAFILE` | `CODE_WITH_COMPILATION_UNITS` | `datafile-task-prompt.txt` + `datafile-formatting-prompt.txt` |
| `ProgrammingLanguageNerStrategy` | `inconsistency-detection/stages-id/programming-language-inconsistency-detection` | `PROGRAMMING_LANGUAGE` | `CODE_WITH_COMPILATION_UNITS` | `programming-language-task-prompt.txt` + `programming-language-formatting-prompt.txt` |
| `ArchitecturalStylePatternNerStrategy` | `inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection` | `ARCHITECTURAL_PATTERN` | `CODE_WITH_COMPILATION_UNITS` | `architectural-style-pattern-task-prompt.txt` + `architectural-style-pattern-formatting-prompt.txt` |

All shipped strategies build a NAER `TwoPartPrompt` from a `<name>-task-prompt.txt` and a `<name>-formatting-prompt.txt` resource pair. The task prompts define what counts as an explicit mention (naming rules, alternative names/abbreviations, coreference handling, per-type exclusions); the formatting prompts pin the JSON shape the recognizer parses (`name`, `type`, `alternativeNames`, `occurrences`). The resources live in each module's `src/main/resources/artemis/prompts/`.

`ComponentArtemisNerStrategy` is the only strategy that grounds the task prompt in repository data: its overridable `getPossibleEntities(DataRepository)` appends a support list containing the names of **all** endpoints of the architecture model in `ModelStates`, rendered as `component entities: ...`. This is why the ArTEMiS stages must run after a model provider when a Component strategy is used, and it is also the extension point the ID evaluation exploits (see [Testing and evaluation](#testing-and-evaluation)).

## Named entity recognition (`ArtemisNer` in detail)

```mermaid
sequenceDiagram
    participant Agent as ArtemisNerAgent
    participant Inf as ArtemisNerInformant
    participant Strategy as ArtemisNerStrategy
    participant Recognizer as NamedEntityRecognizer
    participant ChatModel as cached ChatModel
    participant States as ArtemisConnectionStates
    Agent->>Inf: process()
    Inf->>States: getState(target)
    Inf->>Inf: read SimpleText and wrap it in SoftwareArchitectureDocumentation
    Inf->>Strategy: createPrompt(dataRepository)
    Strategy-->>Inf: TwoPartPrompt
    Inf->>Recognizer: recognize(sad)
    Recognizer->>ChatModel: task prompt plus SAD text
    ChatModel-->>Recognizer: free-form answer
    Recognizer->>ChatModel: formatting prompt plus first answer
    ChatModel-->>Recognizer: JSON array
    Recognizer->>Recognizer: parseAnswer into a NamedEntity set
    Recognizer-->>Inf: set of NamedEntity
    Inf->>Inf: sort by name and transform to NamedArchitectureEntity
    Inf->>States: addNamedEntities
```

*The NER informant flow: the strategy prompt and the cached chat model drive NAER's recognizer, whose parsed output is transformed into named architecture entities and stored per target.*

`ArtemisNerInformant.process()` reads the simple text via `DataRepositoryHelper.getSimpleText`, wraps it as a NAER `SoftwareArchitectureDocumentation`, creates the chat model through `LargeLanguageModel.create()` (the **cached** path), and instantiates NAER's `NamedEntityRecognizer` with `strategy.createPrompt(dataRepository)`. The recognized `NamedEntity`s are sorted by name and transformed into `NamedArchitectureEntity` instances — primary name, sorted set of alternative names, and one `NamedArchitectureEntityOccurrence` per 1-based occurrence line from `NamedEntity.getOccurrenceLines()` — before being added to the per-target state via `addNamedEntities`.

NAER's `NamedEntityRecognizer` performs the LLM interaction: `prompt.process(...)` sends the SAD text to the chat model, and because every shipped strategy uses a `TwoPartPrompt`, this is two calls — a free-form task call whose answer is then converted by a second call into the pinned JSON array. `parseAnswer` extracts the JSON array and maps it into a `NamedEntity` set. On a parse failure the recognizer asks the **same** chat model to reformat the invalid output (a repair prompt echoing the expected format), and if the repaired answer still fails to parse it throws `UncheckedIOException("Both original and repair attempts failed")`.

## Connection generation and matching

`ArtemisConnectionGenerator` spawns one `ArtemisConnectionAgent` per strategy. The agent selects exactly one informant by the strategy's `NamedEntityType` — `COMPONENT` → `ComponentArtemisConnectionInformant`, `CLASS` → `ClassArtemisConnectionInformant`, `DATAFILE` → `DatafileArtemisConnectionInformant` — and throws an `IllegalStateException` for any other type. Adding a new entity family therefore means adding a strategy plus a matching connection informant and extending this dispatch.

### Shared matching machinery (`ArtemisConnectionInformant`)

`ArtemisConnectionInformant` is the abstract base for the three connection informants and provides three kinds of similarity checks:

- **Strong name similarity**: `SimilarityUtils.getInstance().areWordsSimilar` on the primary name and on each alternative name, checked in both directions.
- **Weak name-part similarity**: `areWordsOfListsSimilar` over the split name parts — `NamedArchitectureEntity.getNameParts()` (primary name) and `getAllNameParts()` (primary plus alternative names) versus `ModelEntity.getNameParts()` — also checked in both directions. The base class additionally offers `areWeaklySimilarIncludingAlternativeNameParts`, which the component informant does not currently call.
- **Embedding similarity**: embeddings are computed lazily and memoized per informant (`LinkedHashMap` keyed by the compared entity) for the model endpoint's name and for the NAE's name plus alternative names. The embeddings come from an `EmbeddingCreator` that is created lazily on first use from an `EmbeddingConfiguration` built from two `@Configurable` fields of the abstract informant — `embeddingPlatform` (default `EmbeddingPlatform.OPENAI`) and `embeddingModelName` (default `text-embedding-3-large`) — resolved via `Environment::getEnv` (the `EmbeddingCreator`/`EmbeddingConfiguration` types belong to the external `io.github.ardoco:llm-access` library, version 0.3.1). Two embeddings are considered similar when `dev.langchain4j.store.embedding.CosineSimilarity.between(...)` is at least `EMBEDDING_SIMILARITY_THRESHOLD = 0.6`.

```mermaid
flowchart TD
    START["named entities of the target state"] --> STRONG["phase 1 - strong word similarity on names and alternative names"]
    STRONG -->|"matched"| LINKS["trace link per occurrence"]
    STRONG -->|"unmatched entities"| WEAK["phase 2 - weak similarity on name parts"]
    WEAK -->|"matched"| LINKS
    WEAK -->|"unmatched entities"| EMB["phase 3 - embedding similarity with cosine at least 0.6"]
    EMB -->|"matched"| LINKS
    EMB -->|"still unmatched"| UNLINKED["recorded as unlinkedNamedEntities"]
    LINKS --> STATE["addTraceLinks into the per-target state"]
    UNLINKED --> STATE2["addUnlinkedNamedEntities into the per-target state"]
```

*Escalating matching phases of `ComponentArtemisConnectionInformant`: each phase only sees the entities the previous phases could not link.*

`ComponentArtemisConnectionInformant` applies the three phases in escalation to the architecture model's endpoints: every (entity, endpoint) pair accepted by a phase yields trace links, and entities matched at least once are removed from the unlinked set before the next phase runs. The Class and Datafile informants skip the similarity machinery and match by plain case-insensitive equality: class names (`CodeModelWithCompilationUnits.getClasses()`, including alternative names) and datafile names (the entity name against `name + "." + extension` over `getCodeFiles()`).

Trace-link creation is shared: `createTraceLinks(namedEntity, modelEntity)` emits one `NamedArchitectureEntityToModelTraceLink` **per occurrence** of the matched entity, each carrying the informant as `Claimant` and `DEFAULT_PROBABILITY = 0.92`. This constructor is the only site that builds this link type, so each link in practice carries exactly one claimant whose added probability is what the aggregation reduces (see [The state model](#the-state-model)). After processing, an informant stores its trace links via `state.addTraceLinks(...)` and the entities that matched nothing via `state.addUnlinkedNamedEntities(...)`.

An informant's `after()` hook flushes `LlmCache.cacheManager()` only when the informant actually used embeddings — that is, when its lazily created `EmbeddingCreator` is non-null — so newly computed embedding vectors persist beyond the JVM lifetime.

## The state model

```mermaid
erDiagram
    ArtemisConnectionStates ||--o{ ArtemisConnectionState : "holds one per ArtemisTarget"
    ArtemisTarget ||--o{ ArtemisConnectionState : "keys"
    ArtemisConnectionState ||--o{ NamedArchitectureEntity : "namedEntities"
    ArtemisConnectionState ||--o{ NamedArchitectureEntity : "unlinkedNamedEntities"
    NamedArchitectureEntity ||--o{ NamedArchitectureEntityOccurrence : "occurrences"
    NamedArchitectureEntityOccurrence ||--o{ NamedArchitectureEntityToModelTraceLink : "first endpoint of"
    NamedArchitectureEntityToModelTraceLink }o--|| ModelEntity : "second endpoint"
```

*Data model of the ArTEMiS connection states: a container keyed by `ArtemisTarget`, each state accumulating entities, trace links, and unlinked entities.*

The core API lives in `core/framework/common` under `...core.api.stage.connectiongenerator.artemis`:

- **`ArtemisTarget`** — a serializable record of `(Metamodel, NamedEntityType)`; `getId()` returns the `<METAMODEL>:<ENTITY_TYPE>` string. It is the key of the whole family.
- **`ArtemisConnectionStates`** — a `PipelineStepData` with `ID = "ArtemisConnectionStates"`; resolves one `ArtemisConnectionState` per target and exposes the full `ImmutableMap<ArtemisTarget, ArtemisConnectionState>`.
- **`ArtemisConnectionState`** — an `IConfigurable` state with `addNamedEntities`, `addTraceLinks`, `addUnlinkedNamedEntities` and the corresponding getters.
- **`NamedArchitectureEntity`** — comparable and serializable; identified by `name` plus sorted `alternativeNames` (`equals`/`hashCode` ignore occurrences), with `getNameParts()`/`getAllNameParts()` splitting identifiers for the weak matcher.
- **`NamedArchitectureEntityOccurrence`** — extends `TextEntity`; its id is `<name>-<sentenceNumber>` and `sentenceNumber` is the 1-based line/sentence number of the occurrence.
- **`NamedArchitectureEntityToModelTraceLink`** — extends `TraceLink<NamedArchitectureEntityOccurrence, ModelEntity>`; carries a `Confidence` whose value is aggregated with fixed-order semantics: each claimant's confidences are first reduced to their maximum and these per-claimant maxima are averaged (`AggregationFunctions.AVERAGE`) in the order the claimants first added a confidence (`LinkedHashMap` grouping inside `Confidence.getConfidence()`), so identical addition sequences yield bit-identical probabilities across runs (enforced by `ConfidenceAggregationOrderTest`; details on [Architecture](architecture.md)); `ROLLING_AVERAGE` is the one aggregator that skips the per-claimant reduction and is not used by this link. Confidence is deliberately excluded from `equals`/`hashCode` so it does not affect link identity.

The TLR implementations in `tlr/stages-tlr/artemis/.../states` mirror this API: `ArtemisConnectionStatesImpl` keeps a `LinkedHashMap<ArtemisTarget, ArtemisConnectionState>`, creates missing states on demand in `getState(target)`, and is seeded via `build(targets)` from `ArtemisNer.initializeState()`. `ArtemisConnectionStateImpl` accumulates three plain mutable lists — `namedEntities`, `traceLinks`, and `unlinkedNamedEntities` — and returns immutable views. Both are annotated `@Deterministic`.

Because `NamedEntityType` lives in the `naer` module while the state API lives in core, the ArTEMiS states form the bridge between core and the LLM-based NER stage family (see [Architecture](architecture.md)).

## Runners

### `Artemis` — the standalone approach

`Artemis.setUp(inputText, architectureConfiguration, codeConfiguration, additionalConfigs, outputDir, llm, strategies)` wires exactly the three stages: `ArtemisPreprocessing` (with the architecture configuration forced to `ARCHITECTURE_WITH_COMPONENTS` and the code configuration to `CODE_WITH_COMPILATION_UNITS`), `ArtemisNer`, and `ArtemisConnectionGenerator`. Both model configurations are nullable — the strategy list decides which entity families can run (Component needs the architecture model, Class/Datafile need a code model). The runner rejects metamodels pre-set in the configurations (`IllegalArgumentException("Metamodel shall not be set in configurations. The runner defines the metamodels.")`), calls `LlmCache.ensureConfigured()`, and stores the input text **without** a blank-text check.

### `ArtemisInExArch` and `ArtemisInTransArC` — the hybrid runners

Both hybrids replace the SWATTR-style SAD–SAM linking of an existing pipeline with ArTEMiS NER matching and hard-wire the strategy list to `List.of(new ComponentArtemisNerStrategy())`:

- **`ArtemisInExArch`** (LLM-generated SAM + ArTEMiS matching): `SimpleTextPreprocessingAgent` → `ModelProviderAgent` (code-only) → `LlmArchitectureProviderAgent` (fed `llmForExArch`, the extraction/aggregation prompts, and code features) → `ArtemisNer` + `ArtemisConnectionGenerator` (fed the separate `llmForNer`) → `SamCodeTraceabilityLinkRecovery` → `SadSamCodeTraceabilityLinkRecovery`.
- **`ArtemisInTransArC`** (manual SAM + ArTEMiS matching): `SimpleTextPreprocessingAgent` → `ModelProviderAgent` (architecture + code configurations) → `ArtemisNer` + `ArtemisConnectionGenerator` (fed `llmForNer`) → the same two code-traceability stages.

Both runners reject metamodels in the configurations, reject blank input text with `IllegalArgumentException`, and call `LlmCache.ensureConfigured()`. Because only Component links exist, the transitive SAD→Code combination consumes the ArTEMiS component links (see [Consumption of the results](#consumption-of-the-results)).

### The inconsistency-detection runners

- **`ArtemisInconsistencyDetection`** (`inconsistency-detection/pipeline-id`) is the ArTEMiS pipeline plus one stage: `ArtemisPreprocessing` → `ArtemisNer` → `ArtemisConnectionGenerator` → `ArtemisInconsistencyChecker`, over nullable architecture/code configurations with the usual metamodel guard and blank-text check.
- **`ProgrammingLanguageInconsistencyDetection`** and **`ArchitecturalStylePatternInconsistencyDetection`** run `SimpleTextPreprocessingAgent` and `ArtemisNer` with a single dedicated strategy (`ProgrammingLanguageNerStrategy` / `ArchitecturalStylePatternNerStrategy`) but **no** `ArtemisConnectionGenerator` and no `ArtemisPreprocessing` model step; the NER stage still creates the per-target connection state. They branch on the `CodeConfiguration` type: `ACM_FILE` adds a code-only `ModelProviderAgent` and the checker via `getForCodeModel`, while `DIRECTORY` uses the checker via `getForCodeDirectory` with the code directory path. Both runners take two LLMs — `llmForNer` for recognition and `validationAgentLlm` for the validation agent.

## Inconsistency-detection consumers of the ArTEMiS states

`ArtemisInconsistencyChecker` builds its agents through `ArtemisInconsistencyAgent.createAgents`: one **TEAM** agent per strategy, plus a **MEAT** agent only when the strategy's entity type is `COMPONENT` (`supportsMeatInconsistencies` — the switch returns `false` for `CLASS`, `DATAFILE`, and everything else). Its `initializeState()` seeds `ArtemisInconsistencyStates` (`ID = "ArtemisInconsistencyStates"`) with one state per strategy target.

- `ArtemisTeamInconsistencyInformant` reads the per-target `ArtemisConnectionState` and reports every occurrence of an **unlinked** named entity as a `TextEntityAbsentFromModelInconsistency` with probability `0.92`.
- `ArtemisMeatInconsistencyInformant` collects the model entity ids referenced by existing ArTEMiS trace links and reports every endpoint of the strategy's model that has no link as a `ModelEntityAbsentFromTextInconsistency`.

The two LLM-validated checkers reuse the NER output differently: `AbstractProgrammingLanguageInconsistencyInformant` and `AbstractArchitecturalStylePatternInconsistencyInformant` read the **named entities** (not trace links) of their strategy's target state, take the simple-text line at `sentenceNumber - 1`, and validate the statement. The validation agent is a langchain4j `AiServices` proxy built over `validationAgentLlm.createUncached()` (deliberately bypassing the cache) with read-only code tools, and each validation is retried up to `MAX_VALIDATION_RETRIES = 3` times before the last exception is rethrown. Validated statements and inconsistencies land in the `ProgrammingLanguageInconsistencyState` / `ArchitecturalStylePatternInconsistencyState`. Details of the validation-agent pattern are on [LLM Integration](llm-integration.md) and [Inconsistency Detection](inconsistency-detection.md).

## Consumption of the results

Two consumers read the connection states after the pipeline finishes:

- **`TraceLinkCombiner`** (inside `SadSamCodeTraceabilityLinkRecovery`) prefers the SWATTR `ConnectionStates`; only when those are absent does it read `ArtemisConnectionStates` for the fixed target `new ArtemisTarget(Metamodel.ARCHITECTURE_WITH_COMPONENTS, NamedEntityType.COMPONENT)`. It converts each NER link into a sentence-based link by **decrementing** the 1-based occurrence sentence number (`getSentenceNumber() - 1`) to the 0-based sentence index used elsewhere, wraps it in a `SentenceModelTraceLink` over a synthetic `SentenceEntity`, and combines the result with ArCoTL's SAM–Code links into transitive SAD→Code links. The stage returns without producing anything when the code traceability state, the model states, or both connection sources are missing.
- **`ArdocoResult`** exposes `getArtemisConnectionState(ArtemisTarget)` and `getArtemisInconsistencyState(ArtemisTarget)`, which warn and return `null` when the container is absent. The informants themselves access the container strictly via `DataRepositoryHelper.getArtemisConnectionStates(...)`, which throws `NoSuchElementException` when the states were never created — another reason `ArtemisNer` must run before every consumer.

## Configuration and operations

- **`@NoDefaultConfiguration`**: `ArtemisPreprocessing`, `ArtemisNer`, `ArtemisNerAgent`, and `ArtemisConnectionAgent` (as well as the ID-side `ProgrammingLanguageInconsistencyChecker`, `ArchitecturalStylePatternInconsistencyChecker`, and the LLM-validated agents) carry `@NoDefaultConfiguration` with a `TODO` comment explaining that their agents/informants depend on constructor-passed strategies or LLMs, so reflective default-configuration extraction skips them entirely. Their `@Configurable` fields — notably the stage-level `enabledAgents` list — remain overridable at run time through `applyConfiguration`.
- **Cache and credentials**: the runners call `LlmCache.ensureConfigured()` during `setUp`, which configures the shared llm-access `CacheManager` from the `LLM_CACHE_DIR` environment variable (default `.cache-llm/`). All model and embedding configuration receives `Environment::getEnv`, which resolves values from a project-root `.env` file first and falls back to system environment variables; `OPENAI_API_KEY` is required for the default `text-embedding-3-large` embedding model (as well as the OpenAI chat variants), and `OPENAI_MODEL_NAME`/`OLLAMA_MODEL_NAME` back the `*_GENERIC` chat variants. Alternative embedding platforms exist: Bifrost (`BIFROST_URL`/`BIFROST_API_KEY`) and Ollama (`OLLAMA_EMBEDDING_HOST`/`OLLAMA_EMBEDDING_USER`/`OLLAMA_EMBEDDING_PASSWORD`, a host read separate from the `OLLAMA_HOST` used by chat models). The full variable table is on [Operations](operations.md) and [Quickstart](quickstart.md).
- **Model selection**: NER stages construct the chat model through `LargeLanguageModel.create()` (cached); the ID validation agents use `createUncached()` with a `TODO` noting that llm-access caches tool calls since 0.3.0 (issue #220).

## Testing and evaluation

The ArTEMiS integration tests are LLM-based and therefore manual-only: `ArtemisIT`, `ArtemisInExArchIT`, and `ArtemisInTransarcIT` are `@Disabled("Only for manual execution")`, assume `OPENAI_API_KEY` or `OLLAMA_HOST` is set, and skip on CI. `ArtemisIT` evaluates the three entity families — `ComponentArtemisEvaluation` against PCM architecture models, `ClassArtemisEvaluation` and `DatafileArtemisEvaluation` (plus the `DatafileExtensionArtemisEvaluation` text extension) against cached code models — parameterized over **all** `LargeLanguageModel` values × projects, with an optional multi-run variant gated on the `mutipleRuns` environment variable (the multi-run warning notes that averaging is not meaningful over a warm LLM cache). The hybrids pin `GPT_4_O` for ExArch synthesis and `GPT_5` for NER in their evaluation ITs.

`AbstractArtemisEvaluation` runs a runner, fetches the per-target `ArtemisConnectionState` from the result's data repository, converts the trace links to `<line> -> <endpoint id>` strings, and computes classification metrics against the project's gold standard; the Component evaluation uses lines × endpoints as the confusion-matrix sum. Separately, `ArtemisConnectionInformantTest` covers the embedding configuration of the connection informants: it asserts the `OPENAI`/`text-embedding-3-large` defaults, verifies that `ArtemisConnectionInformant::embeddingPlatform` and `::embeddingModelName` are configurable (e.g. to `BIFROST` with `openai/text-embedding-3-small`), and its live Bifrost/Ollama tests skip unless `BIFROST_URL`+`BIFROST_API_KEY` or `OLLAMA_EMBEDDING_HOST` are set — when they run they assert the expected cache file (e.g. `Embedding_nomic-embed-text.json`) after flushing the cache manager.

The ID evaluation forces missed links with hold-back variants built on the strategy/informant extension points:

- `HoldBackComponentArtemisNerStrategy` extends `ComponentArtemisNerStrategy` and excludes one model element from the grounding list, so the NER cannot link that component and TEAM/MEAT findings are produced for it.
- `HoldbackClassArtemisConnectionInformant` extends `ClassArtemisConnectionInformant` and filters class names out of `getClasses(...)`, forcing unlinked entities.

The run producers around `ArtemisInconsistencyDetection` (`SingleArtemisInconsistencyRunProducer`, the hold-back producers, and `DatafileExtendedArtemisInconsistencyRunProducer`) drive these runs; the evaluation helpers live in `inconsistency-detection/tests-inconsistency`. General test conventions are on [Testing & Evaluation](testing.md).

## Extension points

- **New entity family**: implement `ArtemisNerStrategy` (metamodel + entity type + two prompt resources), add a connection informant extending `ArtemisConnectionInformant`, and extend the `ArtemisConnectionAgent` dispatch switch. No core changes are needed if `NamedEntityType` already covers the type.
- **Prompt tuning**: edit the module's `src/main/resources/artemis/prompts/*.txt`; the formatting prompt must keep the JSON shape NAER parses.
- **Grounding**: override `getPossibleEntities(DataRepository)` like `ComponentArtemisNerStrategy` does.
- **New consumer**: read the per-target state via `DataRepositoryHelper.getArtemisConnectionStates` / `ArdocoResult.getArtemisConnectionState` keyed by `ArtemisTarget`.

## Related pages

- [TLR Approaches](tlr-approaches.md) — where ArTEMiS sits among the runners and how the hybrids combine its links with ArCoTL.
- [NAER Library](naer-library.md) — the recognizer library (`core/naer`): `NamedEntityRecognizer`, prompts, and the `NamedEntity` model.
- [LLM Integration](llm-integration.md) — chat model providers, caching, and the ID validation-agent pattern.
- [Inconsistency Detection](inconsistency-detection.md) — the ID checkers consuming the ArTEMiS states.
- [Architecture](architecture.md) — the state API layering and the `@NoDefaultConfiguration` rule.
- [Code Model](code-model.md) — the code model the Class/Datafile strategies match against.
