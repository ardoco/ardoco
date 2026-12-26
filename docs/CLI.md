# Command-Line Interface

The ARDoCo CLI runs the ARDoCo approaches on your own documentation, architecture models, and code, without writing any Java.
It is a single executable jar that contains all approaches and their dependencies (including the language models), so it is large (about 630 MB).

## Getting the CLI

- **Download**: take `ardoco-cli-<version>.jar` from the assets of a [GitHub release](https://github.com/ardoco/ardoco/releases).
- **Build**: `mvn -pl cli -am package -DskipTests -P cli-jar` creates `cli/target/ardoco-cli-<version>.jar`.

The CLI is released as a GitHub release asset only; it is not deployed to Maven repositories.

## Requirements

- **Java 21 or higher**
- **Memory**: the TeaStore example runs with `-Xmx512m`; we recommend `-Xmx2g` for larger projects, e.g. `java -Xmx2g -jar ardoco-cli.jar ...`.

## Usage

```
java -jar ardoco-cli-<version>.jar <command> [options]
```

```
Usage: ardoco [-hV] COMMAND
Runs ARDoCo approaches on your documentation, architecture models, and code.
  -h, --help      Show this help message and exit.
  -V, --version   Print version information and exit.

Commands:
  arcotl            Recovers trace links between architecture model and code
                      (ArCoTL)
  ardocode          Recovers trace links between architecture documentation and
                      code directly, without architecture model (ArDoCode)
  artemis           Recovers trace links between architecture documentation and
                      architecture model and/or code via LLM-based named entity
                      recognition (ArTEMiS; calls an LLM)
  artemis-exarch    Recovers trace links between architecture documentation and
                      code via an architecture model that an LLM extracts from
                      the documentation (ExArch), finding its components in the
                      text with LLM-based named entity recognition (ArTEMiS;
                      calls LLMs)
  artemis-transarc  Recovers trace links between architecture documentation and
                      code via the architecture model (TransArC), finding the
                      components in the text with LLM-based named entity
                      recognition (ArTEMiS; calls an LLM)
  exarch            Recovers trace links between architecture documentation and
                      code via an architecture model that an LLM extracts from
                      the documentation (ExArch; calls an LLM)
  inconsistency     Detects inconsistencies between architecture documentation
                      and architecture model: elements found only in the text
                      or only in the model
  swattr            Recovers trace links between architecture documentation and
                      architecture model (SWATTR)
  transarc          Recovers trace links between architecture documentation and
                      code via the architecture model (TransArC)
  config            Shows the configuration of ARDoCo
  extract           Extracts code models (.acm, for -c) and architecture models
                      (JSON) to files
```

Use `ardoco <command> --help` for the options of a command.

### Common Options

| Option | Meaning |
|---|---|
| `-d`, `--documentation` | Software architecture documentation (text file) |
| `-m`, `--model` | Software architecture model file |
| `--model-format` | Format of the model: `PCM`, `UML`, or `COMPONENT_LISTING` (case-insensitive) |
| `-c`, `--code` | Source code directory or code model file (`.acm`) |
| `-n`, `--name` | Name of the project, used in the names of the result files; must not contain `/`, `\`, `..`, control characters, or any of `<>:"|?*` |
| `-o`, `--output` | Directory for the results; created if missing |
| `--config` | Configuration file (see [Configuration](#configuration)) |
| `-C` | Single configuration entry `Class::field=value`; repeatable |
| `--verbose` | Log debug messages |

Which options a command needs:

| Command | Required inputs |
|---|---|
| `swattr` | `-d`, `-m`, `--model-format` |
| `arcotl` | `-m`, `--model-format`, `-c` |
| `transarc` | `-d`, `-m`, `--model-format`, `-c` |
| `ardocode` | `-d`, `-c` |
| `inconsistency` | `-d`, `-m`, `--model-format` |
| `exarch` | `-d`, `-c` |
| `artemis` | `-d`, and `-m`/`--model-format` and/or `-c`, as the NER strategies need |
| `artemis-transarc` | `-d`, `-m`, `--model-format`, `-c` |
| `artemis-exarch` | `-d`, `-c` |

All commands also require `-n` and `-o`. The LLM-based commands have further options, see [LLM-Based Approaches](#llm-based-approaches).

## Examples

The examples use the TeaStore files (documentation `teastore.txt`, PCM model `teastore.repository`, code model `codeModel.acm`).

```bash
# SWATTR: documentation <-> model
java -jar ardoco-cli.jar swattr -d teastore.txt -m teastore.repository --model-format PCM -n teastore -o out/swattr

# ArCoTL: model <-> code
java -jar ardoco-cli.jar arcotl -m teastore.repository --model-format PCM -c codeModel.acm -n teastore -o out/arcotl

# TransArC: documentation <-> code via the model
java -Xmx2g -jar ardoco-cli.jar transarc -d teastore.txt -m teastore.repository --model-format PCM -c codeModel.acm -n teastore -o out/transarc

# ArDoCode: documentation <-> code, without model
java -jar ardoco-cli.jar ardocode -d teastore.txt -c codeModel.acm -n teastore -o out/ardocode

# Inconsistency detection: documentation vs. model
java -jar ardoco-cli.jar inconsistency -d teastore.txt -m teastore.repository --model-format PCM -n teastore -o out/inconsistency
```

A `transarc` run writes, for example, `traceLinks_teastore.txt`, `sadSamTlr_teastore.csv`, `samCodeTlr_teastore.csv`, `sadCodeTlr_teastore.csv`, and `inconsistencyDetection_teastore.txt` into the output directory.

## Extracting Models

`ardoco extract` converts source code into code models (`.acm`), which you can pass to the approaches with `-c <file>.acm`, and architecture models into architecture model JSON for other ARDoCo tools (the approaches read architecture models only in the formats of `--model-format`). It replaces the separate CodeModelExtractorCLI and writes the same files.

```
java -jar ardoco-cli.jar extract code -c <directory> -o <file>
java -jar ardoco-cli.jar extract architecture -m <file> --model-format <PCM|UML|COMPONENT_LISTING> -o <file>
```

| Option | Meaning |
|---|---|
| `-c`, `--code` | Source code directory (`extract code`) |
| `-m`, `--model` | Software architecture model file (`extract architecture`) |
| `--model-format` | Format of the model: `PCM`, `UML`, or `COMPONENT_LISTING` (case-insensitive) |
| `-o`, `--output` | The file to write (not a directory); missing parent directories are created, an existing file is replaced |
| `--verbose` | Log debug messages |

The command prints the written file. Missing or invalid inputs, or a destination that is a directory, exit with code 2; a failing extraction exits with code 1.

| CodeModelExtractorCLI | ARDoCo CLI |
|---|---|
| `code <directory> <destination_file>` | `extract code -c <directory> -o <destination_file>` |
| `architecture uml <model_file> <destination_file>` | `extract architecture -m <model_file> --model-format UML -o <destination_file>` |
| `architecture pcm <model_file> <destination_file>` | `extract architecture -m <model_file> --model-format PCM -o <destination_file>` |
| `architecture component_listing <model_file> <destination_file>` | `extract architecture -m <model_file> --model-format COMPONENT_LISTING -o <destination_file>` |

## LLM-Based Approaches

> [!WARNING]
> These commands send your documentation (and, depending on the approach, names from your models and code) to the chosen LLM provider, and each run may
> cost money. Responses are cached (see [LLM Cache](#llm-cache)), so repeating a run with the same inputs and LLM is free.

| Command | LLM options | Further options |
|---|---|---|
| `exarch` | `--llm` | – |
| `artemis` | `--llm` | `--ner-strategy` (required) |
| `artemis-transarc` | `--ner-llm` | – |
| `artemis-exarch` | `--exarch-llm`, `--ner-llm` | – |

### Choosing the LLM

The LLM options are required; there is no default, so you always decide which (paid) model is used. The choices are listed by
`ardoco <command> --help`: `GPT_5_5`, `GPT_4_O`, `GPT_4_1`, `GPT_5_4_NANO`, `GPT_5_4_MINI`, `GPT_5_4`, `GPT_5` (OpenAI), and the generic models
`OPENAI_GENERIC`, `OLLAMA_GENERIC`, and `BIFROST_GENERIC`, whose model name is taken from an environment variable.

### Credentials

The CLI checks before a run that the environment variables of the chosen LLMs are set, and exits with code 2 and the name of each missing variable otherwise.
Variables are read from a `.env` file in the working directory first, then from the environment.

| LLM | Required variables | Optional variables |
|---|---|---|
| OpenAI models (`GPT_…`) | `OPENAI_API_KEY` | `OPENAI_ORGANIZATION_ID` |
| `OPENAI_GENERIC` | `OPENAI_API_KEY`, `OPENAI_MODEL_NAME` | `OPENAI_ORGANIZATION_ID` |
| `OLLAMA_GENERIC` | `OLLAMA_HOST`, `OLLAMA_MODEL_NAME` | `OLLAMA_USER` and `OLLAMA_PASSWORD`, or `OLLAMA_TOKEN` |
| `BIFROST_GENERIC` | `BIFROST_URL`, `BIFROST_API_KEY`, `BIFROST_MODEL_NAME` (with provider prefix, e.g. `openai/gpt-4o-mini`) | – |

ArTEMiS (`artemis`, `artemis-transarc`, `artemis-exarch`) additionally calculates embeddings, with a platform that is independent of the chat LLM and is
configured explicitly (see [Embeddings](#embeddings-artemis-artemis-transarc-artemis-exarch)).

`SEED` overrides the seed sent to the LLM (default `422413373`); changing it also changes the cache.

### NER Strategies (`artemis`)

`--ner-strategy` selects which entities ArTEMiS recognizes in the documentation; it is repeatable and comma-separated, e.g. `--ner-strategy component,class`.

| Strategy | Recognizes | Needs |
|---|---|---|
| `COMPONENT` | Components | the architecture model (`-m`, `--model-format`) |
| `CLASS` | Classes | the code (`-c`) |
| `DATAFILE` | Data files | the code (`-c`) |

A strategy whose input is missing is rejected with exit code 2.

### Embeddings (`artemis`, `artemis-transarc`, `artemis-exarch`)

ArTEMiS compares the recognized entities with the model elements via embeddings. The embedding platform is set by configuration entries, independent of the
chat LLM, and defaults to OpenAI (`text-embedding-3-large`, needs `OPENAI_API_KEY`) even if the chat LLM is another one. Before a run the CLI checks that the
variables of the embedding platform are set and exits with code 2 and the name of each missing variable otherwise.

| `ArtemisConnectionInformant::embeddingPlatform` | Required variables |
|---|---|
| `OPENAI` (default) | `OPENAI_API_KEY` |
| `BIFROST` | `BIFROST_URL`, `BIFROST_API_KEY` |
| `OLLAMA` | `OLLAMA_EMBEDDING_HOST` |

`ArtemisConnectionInformant::embeddingModelName` sets the model (default `text-embedding-3-large`; Bifrost names carry a provider prefix). For example, with
Bifrost for both the LLM and the embeddings:

```bash
java -Xmx2g -jar ardoco-cli.jar artemis -d teastore.txt -m teastore.repository --model-format PCM --llm BIFROST_GENERIC --ner-strategy component \
    -C ArtemisConnectionInformant::embeddingPlatform=BIFROST -C ArtemisConnectionInformant::embeddingModelName=openai/text-embedding-3-large \
    -n teastore -o out/artemis
```

### ExArch (`exarch`, `artemis-exarch`)

ExArch runs in its documentation-only configuration: the LLM extracts the architecture from the documentation.

### LLM Cache

LLM responses are cached in the directory given by the environment variable `LLM_CACHE_DIR`, by default `.cache-llm/` in the working directory. Keep the
directory to avoid paying for the same requests again; delete it to force new requests.

### Examples

```bash
export OPENAI_API_KEY=...

# ExArch: documentation <-> code via an architecture model extracted by the LLM
java -Xmx2g -jar ardoco-cli.jar exarch -d teastore.txt -c codeModel.acm --llm GPT_4_1 -n teastore -o out/exarch

# ArTEMiS: components (model) and classes (code)
java -Xmx2g -jar ardoco-cli.jar artemis -d teastore.txt -m teastore.repository --model-format PCM -c codeModel.acm \
    --llm GPT_4_1 --ner-strategy component,class -n teastore -o out/artemis

# TransArC with a cheaper model for the NER step
java -Xmx2g -jar ardoco-cli.jar artemis-transarc -d teastore.txt -m teastore.repository --model-format PCM -c codeModel.acm \
    --ner-llm GPT_5_4_MINI -n teastore -o out/artemis-transarc
```

## Configuration

The approaches are configurable. Each entry has the form `Class::field=value`.

- `ardoco config defaults` prints the default configuration, one entry per line.
- `--config <file>` loads a configuration file in that format, e.g. created with `ardoco config defaults > ardoco.config` and edited.
- `-C Class::field=value` overrides single entries; it takes precedence over the configuration file, which takes precedence over the defaults.

```bash
java -jar ardoco-cli.jar config defaults > ardoco.config
java -jar ardoco-cli.jar swattr -d teastore.txt -m teastore.repository --model-format PCM -n teastore -o out \
    --config ardoco.config -C CompoundAgentInformant::compoundConfidence=0.7
```

Keys that match no configurable field, e.g., misspelled keys, produce a warning. Not every valid key is part of the defaults: some classes, such as `ArtemisConnectionInformant`, have no default configuration.

## Exit Codes

| Code | Meaning |
|---|---|
| 0 | Success, or help/version was shown |
| 1 | The pipeline failed, or it finished without creating or modifying a file in the output directory |
| 2 | Usage or input error (e.g., unknown option, missing or unreadable input, an input the approach rejects such as an empty documentation, a NER strategy without its input, missing LLM credentials, or an invalid `SEED` or malformed `.env` file) |
