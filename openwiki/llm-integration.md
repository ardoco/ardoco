---
type: "Reference"
title: "LLM Integration"
description: "Cross-system LLM usage shared by TLR and inconsistency detection: the LargeLanguageModel enum and model selection delegated to the external llm-access library, the LlmCache-managed chat and embedding caches, the per-stage prompt resources (in-repo NAER prompts and code-defined ExArch templates), and the langchain4j AiServices validation agents restricted to read-only code tools."
tags: [llm, langchain4j, llm-access, caching, determinism, prompts, validation-agents, reproducibility]
openwiki:
  roles: [domain, architecture]
  change_kinds: [public-api, configuration]
  source_paths: [tlr/stages-tlr/model-provider/src/main/java, tlr/stages-tlr/artemis/src/main/java, tlr/stages-tlr/artemis/src/main/resources, core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/common/readonlytools, core/naer/src/main/java, inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java, inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java]
  symbols: [LargeLanguageModel, LlmCache, CachingChatModel, LlmArchitecturePrompt, LlmArchitectureProviderInformant, ArtemisNerInformant, ArtemisNerStrategy, ProgrammingLanguageValidationLlmAgent, ArchitecturalStylePatternValidationLlmAgent, CodeDirectoryReadOnlyTools, CodeModelReadOnlyTools, ArchitecturalStylePatternStatementValidatorRegistry]
  invariants: ["Models created via LargeLanguageModel.create() are wrapped in the llm-access CachingChatModel with a cache identified by the model's ChatCacheParameter; the four validation agents build with createUncached() (TODO #220 reconsiders this now that llm-access caches tool calls)", "SEED defaults to 422413373 and an unparsable SEED aborts the run", "Every TLR/ID runner calls LlmCache.ensureConfigured() in setUp; the cache manager is static state and must be reset() in tests", "Validation agents are restricted to read-only tools; MAX_VALIDATION_RETRIES is 5 only for the code-directory architectural-style-pattern informant and 3 elsewhere"]
  validation_commands: ["mvn -pl tlr clean verify", "mvn -pl inconsistency-detection clean verify"]
verified:
  - by: openwiki/0.11.0
    at: 2026-12-28T14:58:00.527Z
sources:
  - id: openwiki-source-72aad5dc7092822341541825
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/common/readonlytools/CodeDirectoryReadOnlyTools.java
  - id: openwiki-source-5594c4f4a4aa3285141f28cc
    resource: repo://core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/common/readonlytools/CodeModelReadOnlyTools.java
  - id: openwiki-source-362076034fa5ba8637875033
    resource: repo://core/naer/pom.xml
  - id: openwiki-source-393d8fbb3bd7a251960714d0
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/JsonOutputPrompt.java
  - id: openwiki-source-ccc36d51e208cafae59c8b29
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/NamedEntityRecognizer.java
  - id: openwiki-source-f6b6178158f4fc30a2008574
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/StructuredTextOutputPrompt.java
  - id: openwiki-source-1b371eebc18aac95d889892c
    resource: repo://core/naer/src/main/java/edu/kit/kastel/mcse/ardoco/naer/recognizer/TwoPartPrompt.java
  - id: openwiki-source-175735bbae2438702256767b
    resource: repo://inconsistency-detection/pipeline-id/src/main/java/edu/kit/kastel/mcse/ardoco/id/execution/runner/ArchitecturalStylePatternInconsistencyDetection.java
  - id: openwiki-source-f4cfb62c5a18a88ca09b883c
    resource: repo://inconsistency-detection/pipeline-id/src/main/java/edu/kit/kastel/mcse/ardoco/id/execution/runner/ProgrammingLanguageInconsistencyDetection.java
  - id: openwiki-source-7000d585453bc20767937df4
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ArchitecturalStylePatternNerStrategy.java
  - id: openwiki-source-2a6c56985f74e984d0bc5434
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/AbstractArchitecturalStylePatternInconsistencyInformant.java
  - id: openwiki-source-c763af94ec814b59d1d49ac5
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/CodeDirectoryArchitecturalStylePatternInconsistencyInformant.java
  - id: openwiki-source-ca1a2e7f9bea12767db44edd
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/CodeModelArchitecturalStylePatternInconsistencyInformant.java
  - id: openwiki-source-4d2aa02ef37e07a4e825f7ee
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/llmagents/ArchitecturalStylePatternValidationLlmAgent.java
  - id: openwiki-source-6fbe76fa05aa501e1ca87741
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/validators/ArchitecturalStylePatternStatementValidatorRegistry.java
  - id: openwiki-source-7fd70ef6e6c389e93e42bc02
    resource: repo://inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/validators/ArchitecturalStylePatternValidationContext.java
  - id: openwiki-source-63f4272969e8405bf685d763
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/CodeDirectoryProgrammingLanguageInconsistencyInformant.java
  - id: openwiki-source-945aa30ab4cfbe289305fd43
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/CodeModelProgrammingLanguageInconsistencyInformant.java
  - id: openwiki-source-057086d55b53dfe114866060
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/llmagents/ProgrammingLanguageValidationLlmAgent.java
  - id: openwiki-source-ca715464c226d78184be0e01
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/llmagents/ProgrammingLanguageValidationResult.java
  - id: openwiki-source-e1153af376afd79d9781ec38
    resource: repo://inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/ProgrammingLanguageNerStrategy.java
  - id: openwiki-source-c7af0c692f4fed88d777cca5
    resource: repo://inconsistency-detection/tests-inconsistency/src/test/java/edu/kit/kastel/mcse/ardoco/id/tests/integration/ArchitecturalStylePatternInconsistencyDetectionEvaluationIT.java
  - id: openwiki-source-9c6ae28db6be1ea5b6623315
    resource: repo://inconsistency-detection/tests-inconsistency/src/test/java/edu/kit/kastel/mcse/ardoco/id/tests/integration/ProgrammingLanguageInconsistencyDetectionEvaluationIT.java
  - id: openwiki-source-2355f81d7cf522f8dbdaabd4
    resource: repo://pom.xml
  - id: openwiki-source-05268939a714aa11095abad9
    resource: repo://sample.env
  - id: openwiki-source-2bd4599c9ffad1923ee75c57
    resource: repo://tlr/pipeline-tlr/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/execution/ArtemisInExArch.java
  - id: openwiki-source-35381a0ae1674f356d638277
    resource: repo://tlr/stages-tlr/artemis/pom.xml
  - id: openwiki-source-e6a11af18d07af19ac0ed272
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisConnectionInformant.java
  - id: openwiki-source-c452085c3be8744314c94b28
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisNerInformant.java
  - id: openwiki-source-3db4b953fa4c9dbe8b88791b
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ArtemisNerStrategy.java
  - id: openwiki-source-8d37d254f501bda19e83b9c8
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ClassArtemisNerStrategy.java
  - id: openwiki-source-08efc3c29769fcff609df5d7
    resource: repo://tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/strategies/ComponentArtemisNerStrategy.java
  - id: openwiki-source-db9e7c4d6348537d2dab4db6
    resource: repo://tlr/stages-tlr/artemis/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisConnectionInformantTest.java
  - id: openwiki-source-3020e595ef94d0a0a3df1a37
    resource: repo://tlr/stages-tlr/model-provider/pom.xml
  - id: openwiki-source-13a39754b1871635f3d3754d
    resource: repo://tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LargeLanguageModel.java
  - id: openwiki-source-13c34534b547d1e6937814db
    resource: repo://tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LlmArchitecturePrompt.java
  - id: openwiki-source-a31f1c1bc012461bcca67eaf
    resource: repo://tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LlmArchitectureProviderInformant.java
  - id: openwiki-source-4bb5c117e90fceb82cb69f02
    resource: repo://tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LlmCache.java
  - id: openwiki-source-85b4a223429d7c410998775a
    resource: repo://tlr/stages-tlr/model-provider/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/BifrostChatModelLiveTest.java
  - id: openwiki-source-f5b0f433a088b73bb36bbd69
    resource: repo://tlr/stages-tlr/model-provider/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LargeLanguageModelTest.java
  - id: openwiki-source-1a4a4d28c828284cf4d75ce7
    resource: repo://tlr/stages-tlr/model-provider/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LlmCacheTest.java
  - id: openwiki-source-beb18ecda062904e345893cd
    resource: repo://tlr/tests-tlr/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/tests/integration/ArtemisIT.java
  - id: openwiki-source-f4aa43830655fb133573851b
    resource: repo://tlr/tests-tlr/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/tests/integration/ExArchIT.java
generated: { by: "openwiki/0.11.0", at: "2026-12-28T14:58:00.527Z" }
---

# LLM Integration

ARDoCo uses large language models in two families of stages. The TLR stages *recognize and synthesize*: ArTEMiS named-entity recognition extracts architecturally relevant entities from documentation, and the ExArch approach synthesizes an architecture model from documentation and code. The inconsistency-detection (ID) stages *validate*: the programming-language and architectural-style/pattern checkers ask an LLM agent, equipped with read-only repository tools, whether documentation statements hold against the actual code.

All of these share one provider entry point (`LargeLanguageModel`), one cache manager (`LlmCache` on top of the external **llm-access** library), one seed default, one prompt-resource convention for the NER stages (served by the in-repo NAER module), and one agent pattern (langchain4j **AiServices** with read-only tools). This page documents that shared machinery. Approach-level detection logic lives on [TLR Approaches](tlr-approaches.md) and [Inconsistency Detection](inconsistency-detection.md); the environment variables are tabulated on [Operations](operations.md) and [Quickstart](quickstart.md); test gating is covered on [Testing & Evaluation](testing.md).

## Where LLMs Participate

| Role | Informant / agent | Model accessor | Purpose |
|------|-------------------|----------------|---------|
| NER (ArTEMiS) | `ArtemisNerInformant` (one per `ArtemisNerStrategy`) | `create()` — cached | Recognize named architecture entities (components, classes, datafiles, programming languages, architectural patterns) per strategy prompt |
| SAM synthesis (ExArch) | `LlmArchitectureProviderInformant` | `create()` — cached | Extract component names from documentation/code packages and build an architecture model |
| Statement validation (ID) | `Code{Directory,Model}{ProgrammingLanguage,ArchitecturalStylePattern}InconsistencyInformant` | `createUncached()` | Validate documentation statements via an AiServices agent with read-only tools |
| Embedding (ArTEMiS links) | `ArtemisConnectionInformant` | llm-access `EmbeddingCreator` | Embed entity and endpoint names for cosine-similarity matching; platform and model are configurable (defaults: OpenAI, `text-embedding-3-large`); bypasses `LargeLanguageModel` |

An ID run uses **two distinct model roles**: the pipeline runners accept a `llmForNer` for the NER stage and a separate `validationAgentLlm` for the validation agent, so a large model can do recognition while a cheaper model does per-statement validation.

## LargeLanguageModel: The Provider Entry Point

[`LargeLanguageModel`](../tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LargeLanguageModel.java) is an enum in `tlr/stages-tlr/model-provider`; every constant pairs a human-readable name with a `ChatModelPlatform`, a model name, and a temperature. All LLM stages (TLR and ID) construct their models through it, which makes it the single place where provider selection and the seed are applied. Model construction, authentication, timeouts, and response caching are delegated to the external `io.github.ardoco:llm-access` library (version 0.3.1, managed in the [root pom](../pom.xml) and depended on by the [model-provider](../tlr/stages-tlr/model-provider/pom.xml) and [artemis](../tlr/stages-tlr/artemis/pom.xml) stages).

### Model Variants

| Constant | Human-readable name | Provider model | Temperature |
|----------|---------------------|----------------|-------------|
| `GPT_5_5` | GPT-5.5 | `gpt-5.5-2026-04-23` | 1.0 |
| `GPT_4_O` | GPT-4o | `gpt-4o-2024-08-06` | 0.0 |
| `GPT_4_1` | GPT-4.1 | `gpt-4.1-2025-04-14` | 0.0 |
| `GPT_5_4_NANO` | GPT-5.4 nano | `gpt-5.4-nano-2026-03-17` | 0.0 |
| `GPT_5_4_MINI` | GPT-5.4 mini | `gpt-5.4-mini-2026-03-17` | 0.0 |
| `GPT_5_4` | GPT-5.4 | `gpt-5.4-2026-03-05` | 0.0 |
| `GPT_5` | GPT-5 | `gpt-5-2025-08-07` | 1.0 |
| `OPENAI_GENERIC` | value of `OPENAI_MODEL_NAME` | value of `OPENAI_MODEL_NAME` | 0.0 |
| `OLLAMA_GENERIC` | value of `OLLAMA_MODEL_NAME` | value of `OLLAMA_MODEL_NAME` | 0.0 |
| `BIFROST_GENERIC` | value of `BIFROST_MODEL_NAME` | value of `BIFROST_MODEL_NAME` | 0.0 |

The built-in OpenAI variants are pinned to **dated snapshots**, so a model name never silently floats to a newer release. The `*_GENERIC` variants read their model name from the environment at enum-class initialization and exist for custom or local deployments; a generic constant whose variable is unset fails fast at provider creation with an error naming the variable to set. All constants are evaluated lazily — the provider is only built when `create()` or `createUncached()` is called.

### Delegation to llm-access

Each model is built by a `ChatModelProvider` created from an `LlmConfiguration`. The model name comes from the constant, with the platform switch naming which environment variable supplies it for the generic variants:

```java
private ChatModelProvider createProvider() {
    return new ChatModelProvider(LlmConfiguration.builder(platform)
            .modelName(Objects.requireNonNull(modelName, () -> this.name() + " has no model name; set " + modelNameVariable()))
            .seed(SEED)
            .temperature(temperature)
            .environment(Environment::getEnv)
            .build());
}

private String modelNameVariable() {
    return switch (platform) {
        case OPENAI -> "OPENAI_MODEL_NAME";
        case OLLAMA -> "OLLAMA_MODEL_NAME";
        case BIFROST -> "BIFROST_MODEL_NAME";
        default -> throw new IllegalStateException("Unsupported platform " + platform);
    };
}
```

The enum passes an `environment` accessor (`Environment::getEnv`), so the library reads credentials and hosts itself: `OPENAI_API_KEY` (required) with an optional `OPENAI_ORGANIZATION_ID` for OpenAI; `OLLAMA_HOST` with either `OLLAMA_USER`/`OLLAMA_PASSWORD` basic auth or `OLLAMA_TOKEN` for an OpenAI-compatible endpoint in front of Ollama; and **Bifrost**, an OpenAI-compatible gateway configured via `BIFROST_URL` and `BIFROST_API_KEY` whose model names carry a provider prefix (e.g. `openai/gpt-4o-mini`), per the enum's javadoc and [`/sample.env`](../sample.env). ARDoCo code no longer constructs provider clients (OpenAI, Ollama, or Bifrost), sets timeouts, or checks credentials directly — all of that lives in llm-access.

### Deterministic Seeding

The seed is resolved once at class load from the `SEED` environment variable via the [`Environment`](../core/framework/common/src/main/java/edu/kit/kastel/mcse/ardoco/core/common/util/Environment.java) utility and **defaults to `422413373`**. An unparsable `SEED` value aborts with `IllegalArgumentException` rather than silently degrading to the default. `createProvider()` passes the same seed into every `LlmConfiguration` — cached and uncached models alike — so changing it reproducibly changes every LLM call in a run.

### Cached vs. Uncached Creation

```java
public ChatModel create() {
    ChatModelProvider provider = createProvider();
    Cache<ChatCacheKey> cache = LlmCache.cacheManager().getCache(provider.cacheParameters());
    return new CachingChatModel(provider.createChatModel(), cache);
}
```

`create()` wraps the provider model in llm-access's `CachingChatModel`, backed by a `Cache<ChatCacheKey>` obtained from `LlmCache.cacheManager()` for the provider's `ChatCacheParameter` (see [below](#llmcache-static-cache-manager-for-reproducible-runs) for the resulting cache identity). `createUncached()` returns the provider model directly, so every request reaches the LLM. NER and ExArch model synthesis use the cached accessor; the validation agents still use the uncached accessor — their source comment is now an open TODO ("check whether this agent should stay uncached; llm-access caches tool calls since 0.3.0 (see #220)"), i.e. the historical reason (a cache that cannot support tool calling) no longer applies, and switching the agents to cached models is a pending decision.

Two predicates drive selection logic: `isGeneric()` (constant name ends with `_GENERIC`) and `isOpenAi()` (platform is OpenAI). The ExArch evaluation harness skips generic variants entirely and omits unconfigured generics from result reporting; the ArTEMiS evaluation harness iterates **all** declared values, so generic variants are only exercised when their environment variables are set. `isOpenAi()` today only steers the fail-fast message via the platform switch above (and the cache-name guard test asserts it).

### Who Selects Which Model

| Runner / test | Model parameters |
|---------------|------------------|
| `Artemis` | one `llm` passed to `ArtemisNer` |
| `ExArch` | one `largeLanguageModel` passed to `LlmArchitectureProviderAgent` |
| `ArtemisInTransArC` | `llmForNer` passed to `ArtemisNer` |
| `ArtemisInExArch` | `llmForExArch` → `LlmArchitectureProviderAgent`, `llmForNer` → `ArtemisNer` |
| `ArtemisInconsistencyDetection` | one `llm` passed to `ArtemisNer` |
| `ProgrammingLanguageInconsistencyDetection`, `ArchitecturalStylePatternInconsistencyDetection` | `llmForNer` → `ArtemisNer`, `validationAgentLlm` → the ID checker |

```mermaid
flowchart TD
    RUN["Runner setUp"] -->|"LlmCache.ensureConfigured()"| MGR["LlmCache CacheManager from LLM_CACHE_DIR or .cache-llm/"]
    NER["ArtemisNerInformant and LlmArchitectureProviderInformant"] -->|"llm.create()"| CACHE["CachingChatModel wraps the provider ChatModel"]
    MGR --> CACHE
    CACHE --> KEY{"Prompt already cached for this ChatCacheParameter?"}
    KEY -->|"hit"| HIT["Return stored response without provider call"]
    KEY -->|"miss"| CALL["Delegate to OpenAI, Ollama, or Bifrost, store response in cache"]
    AGENT["LLM validation agents"] -->|"llm.createUncached()"| RAW["Provider ChatModel directly, no cache"]
    EMB["ArtemisConnectionInformant"] -->|"EmbeddingCreator over LlmCache"| FLUSH["Embedding caches flushed in after()"]
```

*Model creation and request flow: every runner's `setUp` configures `LlmCache`; NER and architecture synthesis chat through the llm-access cache; validation agents bypass it (TODO #220); embeddings use separate caches flushed when the informant finishes.*

## LlmCache: Static Cache Manager for Reproducible Runs

[`LlmCache`](../tlr/stages-tlr/model-provider/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LlmCache.java) is a static, synchronized holder for the llm-access `CacheManager` used by **both** the chat models and the NER embeddings. Its purpose is reproducible evaluation: rerunning against the same prompts produces identical results without provider calls, and a crashed run resumes from the cache.

### Lifecycle

- `configure()` builds a `CacheManager` for the directory taken from the `LLM_CACHE_DIR` environment variable, falling back to the default `.cache-llm/` when the variable is unset or blank.
- `configure(String cacheDir)` replaces any previous configuration — this is what tests use to point the cache at a temporary directory.
- `ensureConfigured()` configures only if no manager exists yet; `cacheManager()` configures-on-first-use and returns the manager (or throws if configuration failed). Failing to initialize the cache directory aborts with `IllegalStateException`.
- `reset()` forgets the manager so the next use reconfigures; it is package-private and intended for tests, which reset before and after each test because the manager is JVM-global static state.

**Every TLR and ID runner calls `LlmCache.ensureConfigured()` in `setUp`** — `Artemis`, `ExArch`, `ArtemisInTransArC`, `ArtemisInExArch`, `ArtemisInconsistencyDetection`, `ProgrammingLanguageInconsistencyDetection`, and `ArchitecturalStylePatternInconsistencyDetection` — before defining its pipeline. All LLM-related variables are declared in [`/sample.env`](../sample.env).

### Cache Identity and Persistence

Chat caches are identified by the provider's `ChatCacheParameter` (model name, seed, and temperature), giving **one JSON file per model variant** under the cache directory — e.g. `Chat_gpt-4o-2024-08-06_422413373.json`, with the temperature appended only when non-default (`Chat_gpt-5.5-2026-04-23_422413373_1.0.json`). The guard test [`LargeLanguageModelTest`](../tlr/stages-tlr/model-provider/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/LargeLanguageModelTest.java) pins these file names for every non-generic constant, because changing the platform, model name, seed, or temperature of a constant would silently stop using its existing cache file. Cache contents live in memory and are persisted on `flush()`; tests flush explicitly, and the embedding path flushes in the informant's `after()` hook (see below).

### Configurable Embeddings

The embedding path bypasses `LargeLanguageModel` entirely. [`ArtemisConnectionInformant`](../tlr/stages-tlr/artemis/src/main/java/edu/kit/kastel/mcse/ardoco/tlr/artemis/informants/ArtemisConnectionInformant.java) — the base class of the ArTEMiS connection informants — declares two `@Configurable` fields, `embeddingPlatform` (default `EmbeddingPlatform.OPENAI`) and `embeddingModelName` (default `text-embedding-3-large`), overridable via the usual `Informant::applyConfiguration` keys `ArtemisConnectionInformant::embeddingPlatform` / `::embeddingModelName`. On first use it lazily builds a per-informant llm-access `EmbeddingCreator` from an `EmbeddingConfiguration` (platform + model name + `Environment::getEnv` accessor) and the shared `LlmCache.cacheManager()`, so **embedding caches live in the same directory as the chat caches** (`LLM_CACHE_DIR`). The informant embeds architecture-entity names (with alternative names) and model-endpoint names, caches the vectors in per-instance maps, and treats two names as matching when their cosine similarity reaches `EMBEDDING_SIMILARITY_THRESHOLD = 0.6`. Because the underlying cache manager keeps new embeddings in memory, the informant overrides `after()` to flush the manager once — only when an embedding creator was actually created — so newly calculated embeddings persist at the end of the informant's run instead of disappearing at JVM shutdown.

### Interaction with Evaluation

Because a cache hit returns a stored response without contacting the provider, repeated-run averaging over a warm cache measures nothing about the LLM — the ArTEMiS evaluation harness explicitly warns that multiple-runs evaluation "is not meaningful if the LLM is cached." Delete the cache files (or point `LLM_CACHE_DIR` elsewhere) to force fresh provider calls.

### Cache Backends

llm-access supports layered cache backends configured purely through environment variables (no in-repo consumer): `CACHE_HIERARCHY` (comma-separated cache types, primary first: `LOCAL`, `REDIS`, `REST_REDIS`; default `LOCAL`), `CACHE_REPLACEMENT_STRATEGY` for conflicts between layers (`NONE`, `ERROR`, `OVERWRITE`; default `NONE`), `REDIS_URL`, and the REST/Redis endpoint trio `REST_REDIS_URI`/`REST_REDIS_USERNAME`/`REST_REDIS_PASSWORD`. All are declared (commented out) in [`/sample.env`](../sample.env) with a pointer to the llm-access caching documentation.

## Prompt Resources

The NER stages follow a strict prompt-resource convention: for every entity type there is a **task prompt** and a **formatting prompt**, named `<entity>-task-prompt.txt` and `<entity>-formatting-prompt.txt`.

| Stage module | Prompt resources | Entity type |
|--------------|------------------|-------------|
| `tlr/stages-tlr/artemis` | `class-task-prompt.txt` / `class-formatting-prompt.txt` | `CLASS` |
| `tlr/stages-tlr/artemis` | `component-task-prompt.txt` / `component-formatting-prompt.txt` | `COMPONENT` |
| `tlr/stages-tlr/artemis` | `datafile-task-prompt.txt` / `datafile-formatting-prompt.txt` | `DATAFILE` |
| `inconsistency-detection/stages-id/programming-language-inconsistency-detection` | `programming-language-task-prompt.txt` / `programming-language-formatting-prompt.txt` | `PROGRAMMING_LANGUAGE` |
| `inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection` | `architectural-style-pattern-task-prompt.txt` / `architectural-style-pattern-formatting-prompt.txt` | `ARCHITECTURAL_PATTERN` |

The TLR files live in [`tlr/stages-tlr/artemis/src/main/resources/artemis/prompts/`](../tlr/stages-tlr/artemis/src/main/resources/artemis/prompts/component-task-prompt.txt); the ID stages mirror the same `artemis/prompts/` layout inside their own `src/main/resources`.

### How Informant Code Loads Them

Every `ArtemisNerStrategy` implementation declares its two resource file names as constants, loads their text with the shared default method `readPromptResource`, and composes the result into a `TwoPartPrompt(taskPrompt, formattingPrompt)`. `readPromptResource` reads from the classpath root `PROMPT_RESOURCE_ROOT = "/artemis/prompts/"`; a resource that is not on the classpath fails fast via `Objects.requireNonNull` (a `NullPointerException` from the eager stream check), while a read error surfaces as `IllegalStateException`. `Prompt`, `TwoPartPrompt`, `JsonOutputPrompt`, `StructuredTextOutputPrompt`, `NamedEntityRecognizer`, `NamedEntityType`, and `SoftwareArchitectureDocumentation` come from the **in-repo NAER module** (`core/naer`, artifact `io.github.ardoco.core:naer`, depended on by the tlr artemis stage).

`ArtemisNerInformant.process()` builds a `NamedEntityRecognizer` with `llm.create()` (cached) and `strategy.createPrompt(dataRepository)`, recognizes entities in the SAD text, and stores the results — names, alternative names, and occurrence lines — into the per-target Artemis connection state. One strategy deviates from plain resource loading: `ComponentArtemisNerStrategy` appends a candidate list of the code model's endpoint names to the task prompt, grounding recognition in the extracted model.

The recognizer adds one resilience behavior that matters for LLM budgeting: if the model's answer cannot be parsed into entities, `NamedEntityRecognizer.recognize()` makes **one extra LLM call** asking the model to reformat its invalid output to the prompt's expected output format, and only throws `UncheckedIOException` if the repaired output also fails to parse.

The two prompt halves have distinct jobs, visible in the resource texts themselves: the **task prompt** defines what counts as an explicit mention (naming rules, alternative names, coreference resolution, and per-entity exclusions), and the **formatting prompt** pins the returned JSON shape — `name`, `type`, `alternativeNames`, `occurrences` — that the recognizer parses.

The ExArch architecture synthesis uses a different mechanism: `LlmArchitecturePrompt` is a code-defined enum of template strings (`EXTRACT_FROM_ARCHITECTURE`, `EXTRACT_FROM_CODE`, `AGGREGATION`) consumed by `LlmArchitectureProviderInformant` as sequential chat messages; it is not loaded from classpath resources.

## Validation Agents (langchain4j AiServices)

The two LLM-validated ID stages do not hand-craft chat requests. Each declares an **AiServices agent interface** — [`ProgrammingLanguageValidationLlmAgent`](../inconsistency-detection/stages-id/programming-language-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/llmagents/ProgrammingLanguageValidationLlmAgent.java) and [`ArchitecturalStylePatternValidationLlmAgent`](../inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/llmagents/ArchitecturalStylePatternValidationLlmAgent.java) — and langchain4j generates the proxy that runs the system message, the user message, and the tool-calling loop.

### Interface Shape

Each interface declares **two methods**, one per evidence source:

- `validate...AgainstCodeDirectory(...)` takes an additional `codeProjectPath` parameter and is used when the repository is available on disk;
- `validate...AgainstCodeModel(...)` validates against the in-memory code model and has no path parameter.

Both methods are annotated with `@SystemMessage` (the validation contract and the allowed tool list) and `@UserMessage` with `@V`-bound variables: `namedEntityOccurrence`, the entity name, `fullText`, `line`, and (for the directory variant) `codeProjectPath`. Both return a small record — `ProgrammingLanguageValidationResult` or `ArchitecturalStylePatternValidationResult` — with a `valid` flag and a non-null `explanation`; the architectural-style record adds `valid(...)`/`invalid(...)` factories.

### The Validation Contract

The system messages impose the same core rules in both stages:

1. Use **only the provided read-only tools**; the message enumerates the exact tool surface (directory or model variant — see below).
2. Validate using repository evidence; do not guess.
3. Only **repository-specific claims** are falsifiable. A statement that makes no claim about the repository returns `true`; a claim contradicted by evidence returns `false`; a specific claim the evidence neither supports nor contradicts also returns `true`.
4. The final determination must be based on **actual source-code evidence**; repository documentation may be used only for orientation.

Each stage adds one domain rule: the programming-language agent must explicitly verify claims that something is implemented "**strictly, only, purely, exclusively, or entirely**" in a language, and the architectural-style agent must not accept a **naming coincidence** as proof (a package named `controller` alone does not establish MVC).

### Agent Construction and Tool Registration

All four informants build their agent identically:

```java
this.validationAgent = AiServices.builder(ProgrammingLanguageValidationLlmAgent.class)
        // TODO: check whether this agent should stay uncached; llm-access caches tool calls since 0.3.0 (see #220)
        .chatModel(validationAgentLlm.createUncached())
        .tools(new CodeDirectoryReadOnlyTools(codeProjectPath))
        .build();
```

Code-directory informants install `new CodeDirectoryReadOnlyTools(codeProjectPath)`. Code-model informants install `CodeModelReadOnlyTools` and additionally register a hook:

```java
.beforeToolExecution(before -> codeModelReadOnlyTools.initializeCodeModel())
```

Because the tool object is constructed before the code model exists in the data repository, the hook lazily loads the model on the first tool execution of each validation call.

### Retry Limits

Validation calls are wrapped in a bounded retry loop with `MAX_VALIDATION_RETRIES`:

| Informant | Retries | Exception handling |
|-----------|---------|--------------------|
| `CodeDirectoryArchitecturalStylePatternInconsistencyInformant` | **5** | catches `Exception`, rethrows `RuntimeException(lastException)` |
| `CodeModelArchitecturalStylePatternInconsistencyInformant` | 3 | catches `Exception`, rethrows `RuntimeException(lastException)` |
| `CodeDirectoryProgrammingLanguageInconsistencyInformant` | 3 | catches `IllegalArgumentException`, rethrows it |
| `CodeModelProgrammingLanguageInconsistencyInformant` | 3 | catches `IllegalArgumentException`, rethrows it |

Every failed attempt logs a warning (`Validation failed. Retrying (i/n).`). The asymmetry — five attempts for the filesystem-backed architectural-style check, three everywhere else — is the only place where the two stages differ structurally beyond their tool surface.

```mermaid
flowchart TD
    NE["NER occurrence for a named entity"] --> ST["Statement: sentence number, entity name, line text"]
    ST --> REG{"Specialized validator registered for this pattern name?"}
    REG -->|"yes"| SV["Registry validator validates the context"]
    REG -->|"no"| LOOP["LLM validation agent via AiServices"]
    LOOP -->|"issues tool calls"| TOOLS["Read-only tools: code directory or code model"]
    TOOLS -->|"return bounded evidence"| LOOP
    LOOP --> RES["ValidationResult with valid flag and explanation"]
    SV --> RES
    RES -->|"valid"| VS["Add statement to validated statements"]
    RES -->|"invalid"| INC["Add inconsistency with explanation"]
    LOOP -->|"exception"| RET{"Retry attempts left?"}
    RET -->|"yes"| LOOP
    RET -->|"no"| THROW["Rethrow last exception"]
```

*Validation flow in the LLM-validated ID stages: occurrences become statements; a registered specialized validator (architectural-style stage only) takes precedence over the AiServices agent, which loops against read-only tools under a bounded retry.*

## Read-Only Tool Surfaces

The validation agents are restricted to two tool classes in `core/framework/common`:

| Tool operation | `CodeDirectoryReadOnlyTools` | `CodeModelReadOnlyTools` |
|----------------|------------------------------|--------------------------|
| `listDirectory(path)` | yes | yes |
| `tree(path, maxDepth)` | yes | yes |
| `readFile(path)` | yes | — |
| `readFileLines(path, startLine, endLine)` | yes | — |
| `findFiles(glob)` | yes | yes |
| `search(query)` | yes | — |
| `getFileInfo(path)` | yes | yes |

Each class is annotated `@Deterministic`, and each agent's `@SystemMessage` enumerates exactly the surface its evidence source allows — so a code-model-grounded agent is *unable by construction* to request file contents, because the code model carries structure and metadata but no file bodies.

`CodeDirectoryReadOnlyTools` operates on a real filesystem project root (the constructor rejects null/blank paths and non-directories) and adds content access: full-file reads truncated at 20,000 characters, 1-based inclusive line ranges capped at 1,000 lines, binary detection (NUL-byte sniffing, files over 1 MB treated as unreadable), and a case-insensitive `search` over paths and UTF-8 contents that returns path matches plus line-numbered snippets with one context line and 500-character snippets. It skips the usual generated/IDE directories (`.git`, `.idea`, `.gradle`, `.mvn`, `target`, `build`, `node_modules`, `out`, `bin`) and reports file size and last-modified time via `getFileInfo`.

`CodeModelReadOnlyTools` serves the same navigation operations over the `CODE_WITH_COMPILATION_UNITS` model held in the data repository: directory listings and bounded trees are derived from the model's `CodeFile` paths, `findFiles` matches a glob against model paths, and `getFileInfo` returns model metadata (path, extension, containing directory, compilation-unit reference) rather than filesystem attributes.

### Bounded Responses

All responses are bounded so agent contexts stay small: at most 50 search results, 200 directory entries, 500 tree entries at depth 8, 20,000 characters per file read, 1,000 lines per range read, and 500-character search snippets. Truncation is marked in-band (`[TRUNCATED: …]`, `[TREE TRUNCATED]`, `[SEARCH RESULTS TRUNCATED]`).

### Path Safety

`CodeDirectoryReadOnlyTools` resolves every requested path against the configured project root and rejects **both** lexical traversal (`../../foo`) and symlink escapes (a symlink inside the project pointing outside) with `IllegalArgumentException`. `CodeModelReadOnlyTools` normalizes model-relative paths (backslashes, duplicate slashes, `./` prefixes) and rejects absolute or `../` paths the same way. Because the tools are strictly read-only and side-effect-free, tool execution cannot alter the repository or the pipeline state, which keeps validation runs deterministic.

## Statement Validation Flow

The abstract informants drive the flow. For every named entity the NER stage produced, each occurrence line (addressed by sentence number) becomes a statement; the statement is validated, and results are split into the stage's state as **validated statements** and **inconsistencies with explanations**.

The architectural-style-pattern stage adds a dispatch layer before the LLM: the abstract informant first consults an [`ArchitecturalStylePatternStatementValidatorRegistry`](../inconsistency-detection/stages-id/architectural-style-pattern-inconsistency-detection/src/main/java/edu/kit/kastel/mcse/ardoco/id/informants/validators/ArchitecturalStylePatternStatementValidatorRegistry.java). Names are normalized (trim, lowercase, underscores to dashes, whitespace collapsed) and the **first** validator whose `supports(name)` matches wins; a registered validator therefore takes precedence over the LLM for the pattern names it supports. `withDefaultValidators()` registers none, making the registry an extension point and the LLM the default validator. The registry validators receive an `ArchitecturalStylePatternValidationContext` record (data repository, occurrence, pattern name, full documentation text, sentence text, and the code project path — which only the code-directory informant supplies via `getCodeProjectPathOrNull()`). The programming-language stage has no registry; it always validates through its LLM agent hook.

The stages and their informants are wired by factory methods — `ArchitecturalStylePatternInconsistencyChecker.getForCodeDirectory/getForCodeModel` and `ProgrammingLanguageInconsistencyChecker.getForCodeDirectory/getForCodeModel` — each wrapping a single agent whose informant is constructed with the validation-agent LLM. The pipeline runners then place the NER stage (with `llmForNer`) and the checker stage (with `validationAgentLlm`) into the pipeline; state details are on [Inconsistency Detection](inconsistency-detection.md).

## Evaluation, Tests, and Operations

- **TLR integration tests** (`tests-tlr`) are environment-gated: they run only when `OPENAI_API_KEY` or `OLLAMA_HOST` is set and `CI` is unset (checked in `@BeforeAll` by `ArtemisIT` and inside the test method by `ExArchIT`). `ArtemisIT` parameterizes over **all** `LargeLanguageModel.values()` × evaluation projects; `ExArchIT` skips the `*_GENERIC` constants in its parameter source and in result reporting.
- **ID evaluation ITs** (`tests-inconsistency`, all `@Disabled("Only for manual execution")`) pin their models in code: `LLM = GPT_5_5` for NER and `VALIDATION_AGENT_LLM = GPT_5_4_MINI` for the validation agents, in both the programming-language and the architectural-style-pattern evaluation.
- **Offline unit tests**: the model-provider surefire configuration sets `LLM_CACHE_DIR` to `target/llm-cache-test` and `OPENAI_API_KEY` to a dummy value ("a dummy key never reaches a paid API"), so `LargeLanguageModel.create()` works in unit tests without credentials or network access.
- **Live provider checks** stay local-only: the model-provider's [`BifrostChatModelLiveTest`](../tlr/stages-tlr/model-provider/src/test/java/edu/kit/kastel/mcse/ardoco/tlr/models/informants/BifrostChatModelLiveTest.java) calls the real gateway via `BIFROST_GENERIC.createUncached()` (`chat("Reply with the single word: pong")`, asserting a non-blank reply) and is skipped unless `BIFROST_URL`, `BIFROST_API_KEY`, **and** `BIFROST_MODEL_NAME` are all set; other stage-module live tests gate on `OLLAMA_EMBEDDING_HOST` similarly (see [Testing & Evaluation](testing.md)).
- **Reproducibility recipe**: pinned dated model snapshots + temperature pinning (0.0, or 1.0 for the GPT-5-family reasoning models) + the shared `SEED` (default `422413373`) + the llm-access caches under `LLM_CACHE_DIR` (one JSON file per model variant). Clearing the cache directory forces fresh provider calls.
- **Switching models**: set `OPENAI_MODEL_NAME`, `OLLAMA_MODEL_NAME`, or `BIFROST_MODEL_NAME` and use the `OPENAI_GENERIC`/`OLLAMA_GENERIC`/`BIFROST_GENERIC` constants at runner call sites (a generic constant without its variable fails fast at model creation), or pass any other enum constant directly in the runner `setUp` calls.
- **Adding an entity type or validator**: add a prompt pair under `src/main/resources/artemis/prompts/` and an `ArtemisNerStrategy`; register specialized `ArchitecturalStylePatternStatementValidator` implementations in `ArchitecturalStylePatternStatementValidatorRegistry.withDefaultValidators()` to preempt the LLM for known patterns.

### Environment Variables

All lookups funnel through the `Environment` utility (a `.env` file takes precedence over system environment variables); llm-access receives the same accessor. The full matrix, all declared in [`/sample.env`](../sample.env):

| Variable | Consumer | Effect |
|----------|----------|--------|
| `OPENAI_API_KEY` | llm-access models, `EmbeddingCreator` | Required for every OpenAI-platform model and the embeddings |
| `OPENAI_ORGANIZATION_ID` | llm-access | Optional OpenAI organization |
| `OPENAI_MODEL_NAME` | `LargeLanguageModel.OPENAI_GENERIC` | Model name of the generic OpenAI variant |
| `OLLAMA_HOST` | llm-access | Base URL of the Ollama server |
| `OLLAMA_USER` / `OLLAMA_PASSWORD` | llm-access | HTTP basic auth against Ollama |
| `OLLAMA_TOKEN` | llm-access | Token auth for an OpenAI-compatible Ollama endpoint |
| `OLLAMA_MODEL_NAME` | `LargeLanguageModel.OLLAMA_GENERIC` | Model name of the generic Ollama variant |
| `OLLAMA_EMBEDDING_HOST` | llm-access `EmbeddingCreator` (Ollama platform) | Host of the Ollama embeddings server (distinct from `OLLAMA_HOST`; used e.g. for local `nomic-embed-text`) |
| `OLLAMA_EMBEDDING_USER` / `OLLAMA_EMBEDDING_PASSWORD` | llm-access `EmbeddingCreator` (Ollama platform) | Basic auth for the Ollama embeddings server |
| `BIFROST_URL` | llm-access (Bifrost platform) | Base URL of the OpenAI-compatible Bifrost gateway |
| `BIFROST_API_KEY` | llm-access (Bifrost platform) | API key for the Bifrost gateway |
| `BIFROST_MODEL_NAME` | `LargeLanguageModel.BIFROST_GENERIC` | Model name of the generic Bifrost variant; names carry a provider prefix, e.g. `openai/gpt-4o-mini` |
| `SEED` | `LargeLanguageModel.loadSeed()` | Shared deterministic seed (default `422413373`) |
| `LLM_CACHE_DIR` | `LlmCache.configure()` | Cache directory for chat and embedding caches (default `.cache-llm/`) |
| `CACHE_HIERARCHY`, `CACHE_REPLACEMENT_STRATEGY`, `REDIS_URL`, `REST_REDIS_URI/USERNAME/PASSWORD` | llm-access only | Layered cache backends; no in-repo consumer |
| `MICROSERVICE_URL`, `NLP_PROVIDER_SOURCE` | CoreNLP `ConfigManager` | Stanford CoreNLP microservice endpoint and provider source |
| `SCNLP_SERVICE_USER`, `SCNLP_SERVICE_PASSWORD` | CoreNLP `HttpCommunicator` | Basic auth for the CoreNLP microservice |
| `MODEL_NAME_NER` | — | Declared in `sample.env` but read by no code; leftover from the pre-llm-access NER configuration |

Full semantics are tabulated on [Operations](operations.md).

## Related Pages

| Page | Relationship |
|------|--------------|
| [TLR Approaches](tlr-approaches.md) | The ArTEMiS/ExArch pipelines and stage modules that consume these models |
| [Inconsistency Detection](inconsistency-detection.md) | The LLM-validated checkers, their states, and the detection logic around the agents |
| [Operations](operations.md) | Environment variable reference, dependency versions, CI |
| [Quickstart](quickstart.md) | First-run setup including `.env` and cache directory |
| [Testing & Evaluation](testing.md) | Test gating, evaluation harnesses, nondeterminism coping strategies |
| [Architecture](architecture.md) | The stage → agent → informant pattern these LLM consumers plug into |
