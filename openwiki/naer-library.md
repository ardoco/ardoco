---
type: "Reference"
title: "NAER — Named Entity Recognition Library"
description: "The core/naer library: the LLM-based NamedEntityRecognizer and its builder, the Prompt hierarchy (TwoPartPrompt, JsonOutputPrompt, StructuredTextOutputPrompt), the NamedEntity/SoftwareArchitectureDocumentation model, the ChatModelFactory/ModelProvider abstraction, serialization, and the goldstandard evaluation harness; consumed by the ArTEMiS stage family and the ID checkers."
tags: [naer, ner, llm, langchain4j, recognition, model, prompts, evaluation, library]
sources:
  - id: naer-readme
    resource: repo://core/naer/README.md
  - id: naer-pom
    resource: repo://core/naer/pom.xml
  - id: naer-recognizer
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/NamedEntityRecognizer.java
  - id: openwiki-source-f88710d0f735a53f2e741857
    resource: repo://core/framework/common/pom.xml
  - id: openwiki-source-058fa35a53fcea51698d015a
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/api/stage/connectiongenerator/artemis/ArtemisTarget.java
  - id: openwiki-source-8f2cbd785da2e942360a1e76
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/model/NamedEntity.java
  - id: openwiki-source-919b3e869c79638cfde4fbf8
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/model/NamedEntityReferenceType.java
  - id: openwiki-source-7c0e127a4d36ca36a68f114e
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/model/NamedEntityType.java
  - id: openwiki-source-3357627baf3c6b8f9221cc8b
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/model/SoftwareArchitectureDocumentation.java
  - id: openwiki-source-393d8fbb3bd7a251960714d0
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/JsonOutputPrompt.java
  - id: openwiki-source-46684478b97a9151154b20a5
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/Prompt.java
  - id: openwiki-source-f6b6178158f4fc30a2008574
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/StructuredTextOutputPrompt.java
  - id: openwiki-source-1b371eebc18aac95d889892c
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/TwoPartPrompt.java
  - id: openwiki-source-ee368afad0ab79649e7336d7
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/serialization/NamedEntityDeserializer.java
  - id: openwiki-source-6f0c654aea6a56f9d3ce2791
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/serialization/NamedEntityParser.java
  - id: openwiki-source-be711544ecce5e0ebbbeffbd
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/util/ChatModelFactory.java
  - id: openwiki-source-84835ec5f1b57afe62a4acf3
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/util/Environment.java
  - id: openwiki-source-a0a6aa8c7a470886d8690281
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/util/ModelProvider.java
  - id: openwiki-source-c8504bc4c59c71dc733f9868
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/ArchitectureTest.java
  - id: openwiki-source-f549b1521f84e33932207b73
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/ComponentRecognitionParameterizedTest.java
  - id: openwiki-source-1d95131f81a5a796fd039ea0
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/GoldstandardParser.java
  - id: openwiki-source-824cc111acc668bfd6be0455
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/PromptDeserializer.java
  - id: openwiki-source-b1ef083c4f1ea2ecb36ef8ec
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/PromptTest.java
  - id: openwiki-source-ce85cdf25a263d28ce3cfd4d
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/SimpleComponentOccurrence.java
  - id: openwiki-source-1cb9da58b3b9193555e08a25
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/TestProjectEvaluator.java
  - id: openwiki-source-d06ab2fddd89f3567e5c0ea3
    resource: repo://core/naer/src/test/java/edu/kit/kastel/mcse/ardoco/naer/serialization/NamedEntityParserTest.java
  - id: openwiki-source-c0c5cbf200fe72145aef6b44
    resource: repo://core/naer/src/test/resources/edu/kit/kastel/mcse/ardoco/naer/recognizer/test-config.json
  - id: openwiki-source-b7459f9b4978ff53a518d62a
    resource: repo://core/naer/src/test/resources/evaluation_resources/jabref/goldstandards/goldstandard_NER.csv
  - id: openwiki-source-4953616e2e42dce9b871023a
    resource: repo://core/pom.xml
  - id: openwiki-source-e6a9915b73df8322a4b13396
    resource: repo://core/tests-base/src/main/java/edu/kit/kastel/mcse/ardoco/core/tests/architecture/BasicArchitectureTest.java
  - id: openwiki-source-7000d585453bc20767937df4
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ArchitecturalStylePatternNerStrategy.java
  - id: openwiki-source-e1153af376afd79d9781ec38
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ProgrammingLanguageNerStrategy.java
  - id: openwiki-source-e1a7a3345443ffee8c4d9c44
    resource: repo://inconsistency-detection/tests-inconsistency/src/test/java/edu/kit/kastel/mcse/ardoco/id/tests/ArchitectureTest.java
  - id: openwiki-source-35381a0ae1674f356d638277
    resource: repo://tlr/stages-tlr/artemis/pom.xml
  - id: openwiki-source-c452085c3be8744314c94b28
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisNerInformant.java
  - id: openwiki-source-08efc3c29769fcff609df5d7
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ComponentArtemisNerStrategy.java
  - id: openwiki-source-13a39754b1871635f3d3754d
    resource: repo://tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LargeLanguageModel.java
verified:
  - by: openwiki/0.11.0
    at: 2026-12-28T14:58:00.527Z
generated: { by: "openwiki/0.11.0", at: "2026-12-28T14:58:00.527Z" }
---

# NAER — Named Entity Recognition Library

NAER (*NamedArchitectureEntityRecognition*) is the `core/naer` Maven module (`io.github.ardoco.core:naer`) — a standalone Java library that uses Large Language Models to identify and extract architecturally relevant named entities from textual Software Architecture Documentation (SAD). It supports multiple LLM providers with configurable prompts, a builder-based recognizer, a small domain model with JSON serialization, and a goldstandard-driven evaluation harness. The stage-level consumers live on [ArTEMiS](artemis.md) (the `ArtemisNerStrategy` implementations in `tlr/stages-tlr/artemis` and the two ID stages) and the shared chat-model plumbing used inside the ArTEMiS pipeline is described on [LLM Integration](llm-integration.md).

## Module position and dependencies

`core/naer` builds with Java 21 and is one of the four `core` modules (`framework`, `naer`, `pipeline-core`, `tests-base`) included in both the default `complete` and the `deployment` profile; the `deployment` profile runs `maven-gpg-plugin` signing and Sonatype Central publishing (`central-publishing-maven-plugin` with `autoPublish=true`, deployment name `ardoco-core`), which is how `io.github.ardoco.core:naer` reaches Maven Central. Its main dependencies are `jackson-databind` (parsing), `langchain4j-open-ai` and `langchain4j-ollama` (the two chat-model implementations), `commons-text` (Jaccard similarity for SAD line matching), and `dotenv-java` (own `.env` support). The test scope additionally uses `io.github.ardoco:metrics` (classification metrics for the evaluation harness) and Eclipse Collections. Build the module alone with `mvn clean install -pl core/naer -am`.

Two consumers pull it in:

- **`tlr/stages-tlr/artemis`** depends on `io.github.ardoco.core:naer` at compile scope. The strategy contract `ArtemisNerStrategy` (in TLR) creates NAER `Prompt`s, `ArtemisNerInformant` builds a NAER `NamedEntityRecognizer` per invocation, and the shared API type `ArtemisTarget` (in `core/framework/common`, which also depends on `naer`) pairs a `Metamodel` with NAER's `NamedEntityType`.
- **The ID stages** (`ProgrammingLanguageNerStrategy`, `ArchitecturalStylePatternNerStrategy`) implement the TLR-defined `ArtemisNerStrategy` interface and likewise produce NAER `TwoPartPrompt`s.

NAER is deliberately independent of the TLR `LargeLanguageModel`/`llm-access` stack: it ships its own `ChatModelFactory`, `ModelProvider`, and `Environment` utilities, so a plain `NamedEntityRecognizer` needs nothing outside this module. Inside the ArTEMiS pipeline the informant still uses the TLR-provided chat model (the cached `LargeLanguageModel.create()`), which is a plain langchain4j `ChatModel` — exactly the type NAER expects.

NAER also sits outside the repo-wide ArchUnit enforcement: the `BasicArchitectureTest` rules (including the repo-wide Jackson 3 / no-Jackson-2 rule) are executed from the TLR/ID test modules whose `@AnalyzeClasses` scope covers only the `core`, `tlr`, and `id` packages — not `edu.kit.kastel.mcse.ardoco.naer`. NAER's own `ArchitectureTest` analyzes only its own package with module-specific style rules. This is why NAER may keep using Jackson 2 (`com.fasterxml.jackson.databind`) while the rest of the pipeline has moved to Jackson 3.

## The recognizer: `NamedEntityRecognizer`

`NamedEntityRecognizer` is the library's main class. It is configured through its `Builder`:

- `.chatModel(ChatModel)` — mandatory; a langchain4j `ChatModel`. Passing `null` throws `IllegalArgumentException`.
- `.prompt(Prompt)` — the recognition strategy. Passing `null` throws `IllegalArgumentException`, and leaving it unset fails at `build()` (`Objects.requireNonNull(builder.prompt, "prompt must be set")` in the private constructor), so a recognizer always has both a chat model and a prompt.

The recognition flow is `recognize(sad[, possibleEntities])`:

1. `prompt.process(chatModel, sad, possibleEntities)` — the prompt drives the LLM call(s) itself (see below) and returns the raw answer text.
2. `prompt.parseAnswer(answer, sad)` — the prompt also owns the parsing; on success this yields the `Set<NamedEntity>` result.
3. **LLM-based output repair** — if parsing throws `IOException`, the recognizer makes **one additional LLM call** to the *same* chat model: the repair prompt echoes the prompt's `getExpectedOutputFormat()` contract, the invalid answer, and the parse error, asking the model to reformat its output ("The following output is invalid. Reformat it so it precisely adheres to the following output format: …"). The repaired answer is parsed once more; if that also fails, the recognizer throws `UncheckedIOException("Both original and repair attempts failed")`. This fallback matters for LLM budgeting: a typical NER run is at most one extra call, not an unbounded retry loop.

`possibleEntities` is a `Map<NamedEntityType, Set<String>>` of entity names the caller suspects occur in the SAD; the prompt base class appends them to the prompt text as a support list (see below). The two-argument `recognize(sad)` overload simply passes an empty map.

```mermaid
sequenceDiagram
    participant Caller
    participant Rec as NamedEntityRecognizer
    participant P as Prompt
    participant LLM as ChatModel
    Caller->>Rec: recognize(sad, possibleEntities)
    Rec->>P: process(chatModel, sad, possibleEntities)
    P->>LLM: task prompt plus SAD text
    LLM-->>P: answer (free-form or JSON)
    P-->>Rec: answer
    Rec->>P: parseAnswer(answer, sad)
    alt parse succeeds
        P-->>Caller: Set of NamedEntity
    else parse fails with IOException
        Rec->>LLM: repair prompt (expected format, invalid output, error)
        LLM-->>Rec: repaired answer
        Rec->>P: parseAnswer(repairedAnswer, sad)
        alt repaired parse succeeds
            P-->>Caller: Set of NamedEntity
        else
            Rec-->>Caller: UncheckedIOException both attempts failed
        end
    end
```

*The recognition flow: the prompt both drives the LLM calls and parses the answer; the repair fallback is a single extra call on the same chat model.*

## The prompt hierarchy

`Prompt` (`edu.kit.kastel.mcse.ardoco.naer.recognizer.Prompt`) is the abstract base of all recognition prompts. It holds a fixed system message ("You are a software engineer and software architect."), the user-supplied prompt `text` (rejected when null or blank), and defines three operations subclasses implement:

- `process(chatModel, sad, possibleEntities)` — performs the LLM interaction and returns the answer.
- `parseAnswer(answer, sad)` — parses the answer into `NamedEntity`s, throwing `IOException` when the answer does not conform to the format (this is the exception the recognizer's repair fallback catches).
- `getExpectedOutputFormat()` — a description (including a worked example) of the expected output format, reused verbatim in the repair prompt.

The protected `getText(possibleEntities)` builds the user text: without possible entities it is the plain prompt text; with them it appends `\n\nAs support, here is a list of entities that could be mentioned in the text:\n` followed by one `<type> entities: <name1>, <name2>` line per non-empty type, rendered in lowercase. The base `Prompt` object is never mutated by this — `PromptTest` pins that repeated `process` calls with support lists produce identical, self-contained prompts. Three subclasses ship:

| Prompt | LLM calls | Answer contract | Parsing |
|--------|-----------|-----------------|---------|
| `JsonOutputPrompt` | one | a JSON array of `{name, type, alternativeNames, occurrences}` objects, where `occurrences` are the verbatim SAD lines | `parseAnswer` slices from the first `[` to the last `]` and delegates to `NamedEntityParser.fromJson`; no array bracket pair ⇒ `IOException` |
| `StructuredTextOutputPrompt` | one | the `BEGIN-OUTPUT`/`END-OUTPUT` section format (below) | `parseAnswer` slices between the two markers and delegates to `NamedEntityParser.fromString` |
| `TwoPartPrompt` | two | first call produces free-form content; second call turns it into the same JSON array shape as `JsonOutputPrompt` | as `JsonOutputPrompt` (JSON slicing + `fromJson`) |

`TwoPartPrompt(firstText, secondText)` requires both parts non-blank. Its `process` sends the task prompt (plus SAD and possible-entities support) as the first user message and then a second message — the formatting prompt plus `Last answer:\n<answer1>` — whose response is the JSON array. This is the prompt type every production consumer uses (all `ArtemisNerStrategy` implementations), because it separates "what to find" from "how to format". A static `TwoPartPrompt.getDefault()` bundles a components-only task prompt (including the indirect-reference rule) with a matching formatting prompt as an in-code default; it currently has no repository caller.

The structured-text format is:

```
BEGIN-OUTPUT
<entityType> entities recognized:
<entityName>, '<line>'
...
Alternative names:
<entityName>: <alternativeName1>, <alternativeName2>, ...
...

<entityType2> entities recognized:
...
END-OUTPUT
```

Section headers map a `NamedEntityType` name; the "Alternative names:" section ends with `None` when a component has no aliases. Empty output lines are skipped by the parser.

## The model: `NamedEntity`, types, and SAD

### `NamedEntity`

`NamedEntity` (in `edu.kit.kastel.mcse.ardoco.naer.model`) carries:

- `name` — the primary name; mutable via `changeName(name)`, which pushes the old name into the alternative-name set (used by the evaluation's name unification).
- `type` — a `NamedEntityType`.
- `alternativeNames` — a sorted set of abbreviations/aliases.
- `occurrences` — a sorted set of `Occurrence(sentenceNumber, referenceType)` records; `getOccurrenceLines()` projects them to the 1-based line numbers.
- `sourceText` — the nullable `SoftwareArchitectureDocumentation` the entity was found in; set after parsing and **excluded** from `equals`/`hashCode` (they compare name, type, alternative names, and occurrences only).

`NamedEntityType` currently enumerates `COMPONENT`, `INTERFACE`, `CLASS`, `DATAFILE`, `PROGRAMMING_LANGUAGE`, `ARCHITECTURAL_PATTERN`; the ArTEMiS/ID stage matrix maps these onto metamodel targets. `NamedEntityReferenceType` distinguishes `DIRECT` (the name or an alternative name occurs literally in the sentence) from `INDIRECT` (any other reference, e.g. via a pronoun such as "it").

### `SoftwareArchitectureDocumentation`

`SoftwareArchitectureDocumentation` is the line-indexed SAD container. It can be constructed from a `Path` (which must exist as a regular file) or from raw text, and **both enforce the one-sentence-per-line invariant at construction**: every trimmed line must be non-empty *and* end with `.`, `!`, or `?` (`checkTextFormat()` throws `IllegalArgumentException` otherwise — blank lines are rejected just like unterminated ones). Lines are stored 1-indexed (`getLine(n)`, `getLineCount()`); `getText()` joins them with the system line separator.

Because LLMs echo SAD lines imprecisely, `getLineNumber(textLine)` maps a parser-recovered line back to its number using Jaccard similarity (case-insensitive) over all document lines and requires a similarity score of at least **0.90**; below the threshold it logs a warning and returns `-1`. Consumers treat `-1` as "invalid occurrence" and skip it.

## Serialization: `NamedEntityParser` and `NamedEntityDeserializer`

`NamedEntityParser` is the utility behind every `parseAnswer` implementation:

- `fromJson(json, sad)` — deserializes a JSON array of named entities (Jackson tree walk), requiring `name`, `type` (a valid `NamedEntityType` enum name), `alternativeNames`, and `occurrences`; each occurrence is a SAD line text that is mapped via `sad.getLineNumber(...)`.
- `fromString(str, sad)` — parses the `StructuredTextOutputPrompt` section format with a small state machine (`ParserState`): a `<TYPE> entities recognized:` header selects the current type (an unknown name throws `IOException`), an `Alternative names:` line switches to alias parsing (`<name>: <aliases>` with `None` for empty), and entity lines are `<name>, '<line>'` pairs. Entries before any section header, unknown entity types, and alternative names for unknown entities all raise `IOException`.
- **Reference-type deduction and resilience** — both paths funnel through `addOccurrenceWithDeductedReferenceType`, which checks whether the resolved SAD line contains the entity name or any alternative name (case-insensitively) to derive `DIRECT` vs. `INDIRECT`, and **silently skips occurrences whose line could not be resolved** (`getLineNumber` returned `-1`). Occurrence registration is therefore tolerant of LLM paraphrasing.

`NamedEntityDeserializer` is the Jackson `JsonDeserializer<Set<NamedEntity>>` variant that links every deserialized entity to a given SAD as its `sourceText` (the `@JsonCreator` constructor otherwise leaves it null). It is intended for reading persisted NAER results rather than LLM output.

## The provider abstraction: `ChatModelFactory`, `ModelProvider`, `Environment`

NAER's LLM configuration is self-contained:

- **`ModelProvider`** — `OPEN_AI`, `OLLAMA`, and `LOCAL` (not yet implemented; building it throws `UnsupportedOperationException`). The class javadoc's historical "VDL" naming now maps to the OLLAMA server provider.
- **`ChatModelFactory`** — fluent factory: `ChatModelFactory.withProvider(provider).modelName(...).temperature(...).timeout(seconds).build()`. Defaults are temperature `0.0`, timeout `60`s, and per-provider model defaults `gpt-4.1-nano` (OpenAI) and `phi4:latest` (Ollama) when no model name is set; temperature and timeout are validated (`temperature >= 0`, `timeout >= 1`). The `build()` switch yields an `OpenAiChatModel` (requires `OPENAI_API_KEY`) or an `OllamaChatModel` (requires `OLLAMA_HOST` and, when present, `OLLAMA_USER`/`OLLAMA_PASSWORD` converted into a Basic auth header).
- **`Environment`** — NAER's own dot-env utility. It loads a project-root `.env` file (via `dotenv-java`) when present and otherwise falls back to system environment variables; `getEnv(key)` returns null for missing variables, while `getEnvNonNull(key)` additionally logs an error (and still returns null, so provider construction fails downstream with a clear log trail).

## Evaluation harness

NAER ships a self-contained, LLM-dependent evaluation harness in the test tree. It is **manually gated**: `ComponentRecognitionParameterizedTest` is annotated `@EnabledIfEnvironmentVariable(named = "runEval", matches = ".*")`, so a normal test run skips it entirely and `runEval=1` (any value) activates it.

```mermaid
flowchart TD
    CFG["test-config.json entries"] -->|"PromptDeserializer"| PARAM["ComponentRecognitionParameterizedTest"]
    ENV["runEval env var"] -->|"must be set"| PARAM
    PARAM -->|"ChatModelFactory defaults: OLLAMA provider, JABREF project"| FACT["ChatModel build"]
    PARAM --> EVAL["TestProjectEvaluator.evaluate"]
    EVAL -->|"finds text_ dir and _1SentPerLine.txt"| SAD["SoftwareArchitectureDocumentation"]
    EVAL -->|"useGoldstandardComponentNames"| SUPPORT["recognize with possible entities"]
    EVAL --> REC["NamedEntityRecognizer.recognize"]
    REC --> MATCH["matchAndLogResults"]
    GOLD["goldstandards/goldstandard_NER.csv"] -->|"GoldstandardParser.parse"| MATCH
    MATCH --> METRICS["ClassificationMetricsCalculator precision recall F1"]
```

*The harness: each `test-config.json` entry builds a chat model, prompt, and project, evaluates recognition against the parsed goldstandard, and prints classification metrics.*

### `ComponentRecognitionParameterizedTest`

The test is parameterized by `@MethodSource("loadTestConfig")`, which reads `test-config.json` from the test classpath and deserializes each entry into a `TestConfig` record: `modelProvider`, `model`, `modelTemperature`, `modelTimeoutSeconds`, `testProject`, `prompt`, and `useGoldstandardComponentNames`. The `Prompt` field is polymorphic — a custom `PromptDeserializer` maps the JSON `type` discriminators `STRUCTURED_TEXT_OUTPUT_PROMPT`, `JSON_OUTPUT_PROMPT`, and `TWO_PART_PROMPT` (the latter requiring `second`) onto the concrete NAER prompt classes. Defaults apply per entry: `OLLAMA` provider (the factory's own default rather than an explicit one), `JABREF` test project.

For each entry the test builds a chat model through NAER's `ChatModelFactory` (with per-config model name, timeout, temperature) and delegates to `TestProjectEvaluator.evaluate(project)`. The `TestProject` enum enumerates `BIGBLUEBUTTON`, `JABREF`, `MEDIASTORE`, `TEAMMATES`, `TEASTORE`, and `ALL` — the five benchmark projects of the evaluation resources — and `ALL` iterates every project directory. A larger pool of alternative configurations (different prompt types, temperatures, models) is kept in `more-test-configs.json` beside the active one.

### `TestProjectEvaluator`

`TestProjectEvaluator` performs the per-project evaluation against `evaluation_resources/<project>/`:

1. **SAD discovery** — a directory named `text_*` containing a `*_1SentPerLine.txt` file (the one-sentence-per-line text NAER requires).
2. **Recognition** — a `NamedEntityRecognizer` built from the injected chat model and (optionally) prompt; when `useGoldstandardComponentNames` is true, `recognize(sad, GoldstandardParser.getPossibleComponents(dir))` runs the support-list variant grounded in goldstandard names.
3. **Ground truth** — `GoldstandardParser.parse` reads `goldstandards/goldstandard_NER.csv` (skipping the header) into `NamedEntity`s of type `COMPONENT` with `DIRECT` occurrences per `<name>,<sentence>` row. Goldstandard entities carry no alternative names and no `sourceText`.
4. **Metrics** — `matchComponentNames` lowercases all names on both sides and unifies each recognized component with its ground-truth equivalent (name-pool intersection over primary and alternative names, with the literal word "component" stripped from the comparison), then `matchAndLogResults` compares `SimpleComponentOccurrence(name, sentenceNumber)` sets with the `io.github.ardoco:metrics` `ClassificationMetricsCalculator`, printing precision/recall/F1 and sorted false positives/negatives.

`GoldstandardParser.getPossibleComponents(projectDir)` additionally extracts the component-name pool from the project's `model_*/uml/modelElementID_to_ComponentName.csv`, returning it as the `Map<NamedEntityType, Set<String>>` support list — the same shape the recognizer accepts and the same grounding idea `ComponentArtemisNerStrategy` applies in production (there from the extracted model's endpoints rather than the goldstandard CSV).

### Benchmark resources

Each of the five project directories (`bigbluebutton`, `jabref`, `mediastore`, `teammates`, `teastore`) follows the same layout: a `text_<year>/` directory with the `*_1SentPerLine.txt` SAD (e.g. `jabref_1SentPerLine.txt`), a `goldstandards/` directory with `goldstandard_NER.csv` (and often a gold standard for SAD↔SAM links), and a `model_<year>/` directory with model artifacts including `modelElementID_to_ComponentName.csv` for grounding.

## Focused tests

Besides the gated evaluation, the test tree runs on every CI build:

- **`NamedEntityParserTest`** — pins the structured-text parsing contract: sections, occurrences (expected exact 1-based lines), alternative names (`service, auth` on `AuthenticationService`; `None` on `UserDatabase`), the `IOException` cases (entries before any section header, unknown entity type, alias for unknown entity), and that blank input parses to an empty set.
- **`PromptTest`** — pins prompt semantics with a recording fake `ChatModel`: processing with possible entities embeds the support list in the user message (`component entities: UserDatabase`) without mutating the prompt text, repeated recognition with the same prompt is stable (identical results, exactly one "As support" occurrence per message), and the recognizer returns the parsed entity set.
- **`ArchitectureTest`** — ArchUnit rules for the module: no `forEach` on streams/lists (functional style), no `HashMap`/`HashSet` in favor of linked variants, `equals`/`hashCode` pairs for `Comparable` implementers, and sorted collections restricted to comparable element types.

## Usage patterns

Minimal recognition with defaults:

```java
NamedEntityRecognizer recognizer = new NamedEntityRecognizer.Builder(Path.of("sad.txt")).build();
Set<NamedEntity> entities = recognizer.recognize();
```

> Note: the README's quick examples predate the current API surface — `Builder` is now the no-arg form and requires an explicit `.chatModel(...)` *and* `.prompt(...)`, and `recognize` takes the `SoftwareArchitectureDocumentation` rather than a path. The constructor-driven flow below reflects the code.

Custom configuration with support-list grounding:

```java
ChatModel chatModel = ChatModelFactory.withProvider(ModelProvider.OPEN_AI)
        .modelName("gpt-4.1").temperature(0.5).timeout(60).build();

SoftwareArchitectureDocumentation sad = new SoftwareArchitectureDocumentation(Path.of("sad.txt"));
NamedEntityRecognizer recognizer = new NamedEntityRecognizer.Builder()
        .chatModel(chatModel)
        .prompt(new JsonOutputPrompt("Perform NER and use the following output format..."))
        .build();

Map<NamedEntityType, Set<String>> possibleEntities =
        Map.of(NamedEntityType.COMPONENT, Set.of("AuthenticationService", "UserDatabase"));
Set<NamedEntity> entities = recognizer.recognize(sad, possibleEntities);
```

In the ArTEMiS pipeline the pattern is identical except that the chat model comes from `LargeLanguageModel.create()` and the prompt from `strategy.createPrompt(dataRepository)` (see [ArTEMiS](artemis.md)).

## Extension points

- **New output format**: subclass `Prompt`, implement `process`/`parseAnswer`/`getExpectedOutputFormat`, and register a type discriminator in `PromptDeserializer` (test scope) if it must be loadable from `test-config.json`.
- **New entity type**: extend the `NamedEntityType` enum (a section header with an unknown type fails fast, so prompt and parser always agree) and pair it with a strategy on the consumer side.
- **New provider**: implement the next `buildLocalModel()`-style case in `ChatModelFactory`; `ModelProvider.LOCAL` is the placeholder.
- **Different SAD format**: the one-sentence-per-line invariant is enforced in `SoftwareArchitectureDocumentation`; a lenient text wrapper would be a new model type, not a flag.

## Related pages

- [ArTEMiS](artemis.md) — the stage family that consumes NAER via `ArtemisNerStrategy` and `NamedEntityRecognizer`.
- [LLM Integration](llm-integration.md) — the chat model providers, caching, and environment plumbing NAER sits beside (and deliberately does not depend on).
- [Inconsistency Detection](inconsistency-detection.md) — the ID stages whose strategies create NAER prompts for `PROGRAMMING_LANGUAGE` and `ARCHITECTURAL_PATTERN`.
- [Testing & Evaluation](testing.md) — general test conventions; this page covers the NAER-specific harness.
- [Quickstart](quickstart.md) — environment variables such as `OPENAI_API_KEY` and `OLLAMA_HOST` used by `ChatModelFactory`.
