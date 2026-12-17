# Knowledge Graph Storage (Neo4j)

ArDoCo can write the results of a run into a Neo4j knowledge graph and export that graph as a JSON file. This page explains how to turn the storage mode on, what it writes and how it is built.

## What It Does

- By default (storage mode `memory`), ArDoCo keeps a run's results only in the in-memory **DataRepository**, see [Data Repository](pipeline#data-repository-blackboard-pattern).
- With the storage mode `knowledgegraph`, the DataRepository stays the working store. In addition, ArDoCo writes the run's results into a Neo4j database while the run is going on.
- At the end of a successful run, ArDoCo exports the run's graph as one JSON file and then deletes all data in the database.
- Nothing is read back from the database during a run, so the results (the output files of the run) are the same in both modes.

## Requirements

- **A Neo4j 5 database used only by ArDoCo.** Every knowledge-graph run deletes all data in its database, at the start and at the end of the run (see [What Happens in a Run](#what-happens-in-a-run)).
- **The module `neo4j-schema`** (group `io.github.ardoco.core`) on the runtime classpath. It provides the Neo4j backend; without it, a knowledge-graph run fails at set-up with a message asking for a module that provides a `PersistenceHandlerProvider`.

The tests use the image `neo4j:5.26.28`. A database without authentication on the default Bolt port:

```bash
docker run --rm -p 7687:7687 -e NEO4J_AUTH=none neo4j:5.26.28
```

- **Without a password** (as above), leave the password unset: the connection then uses no authentication.
- **With a password:** start the database with `-e NEO4J_AUTH=neo4j/<password>` instead of `-e NEO4J_AUTH=none` (see the [Neo4j Docker documentation](https://neo4j.com/docs/operations-manual/5/docker/introduction)), and set the same password in ArDoCo with `NEO4J_PASSWORD` or the configuration key `Neo4jPersistenceHandlerProvider::password` (see [Settings](#settings)).

## Turning It On

Set the storage mode in the additional configuration of a runner:

```
PersistenceBridge::storage=knowledgegraph
```

A runner receives the additional configuration as a map in its `setUp` method, for example the TransArC runner:

```java
var configs = SortedMaps.immutable.with("PersistenceBridge::storage", "knowledgegraph");
var runner = new Transarc(projectName);
runner.setUp(text, new ArchitectureConfiguration(architecture, ModelFormat.PCM),
        new CodeConfiguration(code, CodeConfiguration.CodeConfigurationType.ACM_FILE), configs, outputDir);
runner.run();
```

- The default is `memory`, also when the key is absent. Any other value is rejected with an error that names the valid values.
- The pipeline runners apply the storage setting in their `setUp` (`applyPersistenceConfiguration`); three runners do not yet, see [Known Limits](#known-limits).
- **One storage setting per JVM:** the setting is global. If another runner with a different storage mode, connection or configuration is set up between the set-up and the run of a runner, that run fails before any write. Set up and run one runner at a time.

## Settings

| Setting | Configuration key | Environment variable | Default |
|---------|-------------------|----------------------|---------|
| Storage mode | `PersistenceBridge::storage` | - | `memory` |
| Uri | `Neo4jPersistenceHandlerProvider::uri` | `NEO4J_URI` | `bolt://127.0.0.1:7687` |
| Username | `Neo4jPersistenceHandlerProvider::username` | `NEO4J_USERNAME` | `neo4j` |
| Password | `Neo4jPersistenceHandlerProvider::password` | `NEO4J_PASSWORD` | none (no authentication) |
| Export path | `PersistenceBridge::knowledgeGraphExportPath` | `ARDOCO_KNOWLEDGE_GRAPH_EXPORT_PATH` | see [The Export File](#the-export-file) |
| Allow wipe | `PersistenceBridge::knowledgeGraphAllowWipe` | `ARDOCO_KNOWLEDGE_GRAPH_ALLOW_WIPE` | `false` |

- A configuration key wins over its environment variable. For the connection settings and allow wipe, a blank value counts as not set.
- Environment variables are also read from a `.env` file in the working directory; its values win over the system environment. The file `sample.env` in the repository lists the variables of this page.
- **Secrets are not stored in the graph:** the run configuration saved in the `RunMetadata` node drops every key whose field name (the part after the last `::`) contains `password`, `secret`, `token`, `credential` or `apikey` or ends with `key`, and masks the user info in uri values. To notice a changed connection, ArDoCo keeps only a SHA-256 digest of the password, in memory.

## What Happens in a Run

1. **Before the run**, ArDoCo checks the database and deletes all data in it, because a crashed earlier run cannot clean up after itself.
   - An empty database is cleaned without a warning.
   - Data with a `RunMetadata` node was left by an earlier ArDoCo run and is deleted with a warning.
   - Other data is deleted only if the allow-wipe setting is `true`. Otherwise the run stops before any write and leaves the database untouched.
2. **During the run**, the run first writes a `RunMetadata` node and a `Project` node. Each pipeline step then runs in one write scope: noun mappings, recommended instances, named entities, trace links, inconsistencies and noun-mapping deletions are collected and written right after the step, in this order, in batches of at most 2000 items. Each architecture and code model is written once when it is added, the preprocessed text when it is stored in the DataRepository.
3. **After a successful run**, ArDoCo writes the finish time into the `RunMetadata` node, exports the graph and deletes all data in the database.
4. **After a failed run**, ArDoCo deletes all data in the database (best effort) and the run fails with no partial results.

A trace link whose source or target is missing in the graph, or found more than once, is an error and fails the run.

## The Export File

- **Name:** `knowledgeGraph_<project>.json`, UTF-8.
- **Directory**, in this order:
  1. the output directory of the runner, when the run has one;
  2. the configuration key `PersistenceBridge::knowledgeGraphExportPath`;
  3. the environment variable `ARDOCO_KNOWLEDGE_GRAPH_EXPORT_PATH`;
  4. the directory `knowledge-graph` in the working directory.
- **Structure:** a lossless dump of every node and relationship:

```json
{
  "nodeCount" : 1777,
  "relationshipCount" : 10962,
  "nodes" : [ { "id" : "...", "labels" : [ "Sentence", "Traceable" ], "properties" : { } } ],
  "relationships" : [ { "id" : "...", "type" : "TRACES_TO", "startNodeId" : "...", "endNodeId" : "...", "properties" : { } } ]
}
```

- `id`, `startNodeId` and `endNodeId` are Neo4j element ids. They connect the entries within one file and mean nothing outside it.
- **Two exports of the same input have the same content but are not byte-identical:**
  - some ids are random: the ids of the text, the words and the phrases, of both models, of the inconsistencies, of noun mappings and of recommended instances;
  - the run metadata holds the start and finish times;
  - the order of the entries follows the database.

## Graph Model

Some labels appear only in some pipelines: code-model labels only in runs with a code model, inconsistencies only in inconsistency detection, `SimpleText` and the named-entity labels only in the ArTEMiS pipelines.

| Label | What it represents |
|-------|--------------------|
| `Project` | The project of a run: its name and the raw input text |
| `RunMetadata` | One run of a project: start and finish time and the run configuration as JSON |
| `Text` | The preprocessed documentation text |
| `SimpleText` | The text of the simple text preprocessing, with its lines (ArTEMiS pipelines) |
| `Sentence` | A sentence of the documentation: number and text |
| `Word` | A word: position, text, lemma and part-of-speech tag |
| `Phrase` | A phrase of a sentence: text and type |
| `ArchitectureModel` | An architecture model: model id and metamodel |
| `ArchitectureItem` | Common label of the items of an architecture model |
| `ArchitectureComponent` | A component of an architecture model |
| `ArchitectureInterface` | An interface of an architecture model |
| `ArchitectureMethod` | A method signature of an architecture interface |
| `CodeModel` | A code model: model id and metamodel |
| `CodeItem` | Common label of the items of a code model |
| `CodeModule` | A module of a code model |
| `CodePackage` | A package of a code model |
| `CodeAssembly` | An assembly of a code model |
| `CodeCompilationUnit` | A compilation unit (source file) of a code model |
| `Datatype` | Common label of classes and interfaces of a code model |
| `ClassUnit` | A class of a code model |
| `InterfaceUnit` | An interface of a code model |
| `ControlElement` | A control element (for example a method) of a code model |
| `CodeFile` | A file of a code model: name, path elements, extension and the id of its compilation unit |
| `NounMapping` | A noun mapping of the text extraction |
| `RecommendedInstance` | A recommended instance of the recommendation generator |
| `NamedArchitectureEntity` | A named architecture entity found by the ArTEMiS pipelines |
| `NamedArchitectureEntityOccurrence` | One occurrence of a named architecture entity in a sentence |
| `Inconsistency` | Common label of the inconsistencies |
| `TextInconsistency` | An inconsistency found in a sentence of the documentation |
| `ModelInconsistency` | An inconsistency of an architecture or code model item |
| `Traceable` | Common label of the nodes that can be the end of a trace link |

| Type | From | To | Meaning |
|------|------|----|---------|
| `HAS_SENTENCE` | `Text`, `SimpleText` | `Sentence` | The sentences of a text |
| `NEXT_SENTENCE` | `Sentence` | `Sentence` | The next sentence |
| `CONTAINS_WORD` | `Sentence`, `Phrase` | `Word` | The words of a sentence or phrase |
| `NEXT_WORD` | `Word` | `Word` | The next word |
| `DEPENDENCY` | `Word` | `Word` | A dependency, with the property `dependencyType` |
| `HAS_ROOT_PHRASE` | `Sentence` | `Phrase` | The root phrases of a sentence |
| `HAS_CHILD_PHRASE` | `Phrase` | `Phrase` | The child phrases of a phrase |
| `HAS_COMPONENT` | `ArchitectureModel` | `ArchitectureComponent` | The components of a model |
| `HAS_INTERFACE` | `ArchitectureModel` | `ArchitectureInterface` | The interfaces of a model |
| `HAS_SUBCOMPONENT` | `ArchitectureComponent` | `ArchitectureComponent` | A subcomponent |
| `PROVIDES_INTERFACE` | `ArchitectureComponent` | `ArchitectureInterface` | A provided interface |
| `REQUIRES_INTERFACE` | `ArchitectureComponent` | `ArchitectureInterface` | A required interface |
| `HAS_METHOD` | `ArchitectureInterface` | `ArchitectureMethod` | The method signatures of an interface |
| `CONTAINS_CODE_ROOT` | `CodeModel` | `CodeItem` | The root items of a code model |
| `HAS_REPOSITORY_ITEM` | `CodeModel` | `CodeItem` | Every item of the code repository |
| `CONTAINS_CODE_ITEM` | `CodeItem` | `CodeItem` | The content of a code item |
| `EXTENDS` | `Datatype` | `Datatype` | An extended datatype |
| `IMPLEMENTS` | `Datatype` | `Datatype` | An implemented datatype |
| `REFERENCES_DATATYPE` | `Datatype` | `Datatype` | A referenced datatype |
| `HAS_CODE_FILE` | `CodeModel` | `CodeFile` | The files of a code model, with the property `index` (position in the model) |
| `FILE_OF` | `CodeFile` | `CodeCompilationUnit` | The compilation unit of a file |
| `MAPS_WORD` | `NounMapping` | `Word` | The words of a noun mapping |
| `HAS_REFERENCE_WORD` | `NounMapping` | `Word` | The reference words of a noun mapping |
| `IN_PHRASE` | `NounMapping` | `Phrase` | The phrases of a noun mapping |
| `HAS_NAME_MAPPING` | `RecommendedInstance` | `NounMapping` | The name mappings of a recommended instance |
| `HAS_TYPE_MAPPING` | `RecommendedInstance` | `NounMapping` | The type mappings of a recommended instance |
| `HAS_OCCURRENCE` | `NamedArchitectureEntity` | `NamedArchitectureEntityOccurrence` | The occurrences of a named entity |
| `HAS_INCONSISTENCY` | `Sentence`, `ArchitectureItem`, `CodeItem` | `Inconsistency` | The inconsistencies of a sentence or model item |
| `TRACES_TO` | see below | see below | A trace link, with the properties `traceLinkType` and `confidence` |

The property `traceLinkType` of `TRACES_TO` tells the kind of trace link:

| `traceLinkType` | From | To |
|-----------------|------|----|
| `SENTENCE_ARCHITECTURE` | `Sentence` | `ArchitectureItem` |
| `SENTENCE_CODE` | `Sentence` | `CodeItem` |
| `ARCHITECTURE_CODE` | `ArchitectureItem` | `CodeItem` |
| `RECOMMENDATION_ARCHITECTURE` | `RecommendedInstance` | `ArchitectureItem` |
| `RECOMMENDATION_CODE` | `RecommendedInstance` | `CodeItem` |
| `NER_ARCHITECTURE` | `NamedArchitectureEntityOccurrence` | `ArchitectureItem` |
| `NER_CODE` | `NamedArchitectureEntityOccurrence` | `CodeItem` or `CodeFile` |

In the TransArC pipeline, the final documentation-to-code result has no relationship of its own: each of its links is a `SENTENCE_ARCHITECTURE` relationship followed by an `ARCHITECTURE_CODE` relationship.

## Tests

- The Neo4j tests start the database with **Testcontainers**, so a build needs a running Docker. Without Docker, these tests fail with a message that names Docker.
- `-Dardoco.neo4j.testDatabase=local` runs the tests in `tests-tlr` against a local Neo4j at `bolt://127.0.0.1:7687` instead of a container; `-Dardoco.neo4j.allowWipe=true` allows them to clear a non-empty local database.
- The **memory-versus-graph test** `MemoryVsNeo4jConsistencyTest` runs each case once in memory mode and once in knowledge-graph mode and compares the outputs and the exported graph. It is opt-in because it runs eleven cases in both modes and takes several minutes:

```bash
mvn verify -pl tlr/tests-tlr -am -DskipITs -Dtest=MemoryVsNeo4jConsistencyTest \
    -Dardoco.tests.memoryVsNeo4j=true -Dsurefire.failIfNoSpecifiedTests=false
```

- `-Dardoco.tests.memoryVsNeo4j.cases=teastore-transarc,jabref-swattr` runs only the named cases (`<project>-<pipeline>`, comma-separated).

## For Developers

- **Backend-neutral API** in `core/framework/common`, package `edu.kit.kastel.mcse.ardoco.core.common.persistence`:
  - `PersistenceBridge`: the storage setting, the write scopes and the access to the backend; stages call its static methods, which do nothing in memory mode;
  - `PersistenceHandler`: what a backend writes, deletes, inspects and exports;
  - `PersistenceHandlerProvider`: finds the connection settings and creates the handler;
  - `PersistenceStorage` (`memory`, `knowledgegraph`) and `RunMetadataFilter` (the secret filter of the run metadata).
- **Neo4j backend** in `core/neo4j-schema`, package `edu.kit.kastel.mcse.ardoco.core.neo4jschema`. `Neo4jPersistenceHandlerProvider` is registered in `META-INF/services/edu.kit.kastel.mcse.ardoco.core.common.persistence.PersistenceHandlerProvider`, and `PersistenceBridge` finds it with `ServiceLoader`. The runner modules do not depend on this module at compile time.
- **Runner hook:** each runner calls `applyPersistenceConfiguration(additionalConfigs)` in its `setUp`, before the pipeline is defined. `Ardoco.run()` holds the run lifecycle described above.
- **Batched writes:** `Pipeline` runs each pipeline step inside `PersistenceBridge.withDeferredWrites(...)`. Nested scopes join the outer one; on failure, the collected writes are dropped, because the run's failure wipes the database anyway.
- **A new backend** implements `PersistenceHandlerProvider` (`connection` and `createHandler`) and `PersistenceHandler`, and registers the provider in its own `META-INF/services` file. `PersistenceBridge` uses the first provider that `ServiceLoader` finds.

## Known Limits

- **Code-model fields not stored:** start and end lines and callee names of control elements, start and end lines of datatypes, and imported module names of compilation units and assemblies are not stored in the graph. Code files are stored. No pipeline stage reads these fields back from the graph.
- **LLM pipelines not verified:** the LLM-based pipelines (ArTEMiS, ArTEMiS in ExArch, ArTEMiS in TransArC, ExArch) write to the graph through the same hooks, but they are not verified end to end in knowledge-graph mode. Testing them needs custom LLM endpoints, see [issue #224](https://github.com/ardoco/ardoco/issues/224).
- **LLM-only inconsistency-detection runners not wired:** `ArtemisInconsistencyDetection`, `ProgrammingLanguageInconsistencyDetection` and `ArchitecturalStylePatternInconsistencyDetection` do not apply the storage setting yet.
- **Some evaluation code models lack type-reference lists:** the evaluation code models in the repository have empty type-reference lists, because they were extracted before the code extractor was fixed. The graph stores what the models contain.

## Related Documentation

- [Pipeline Architecture](pipeline) - How pipeline steps and the DataRepository work
- [Intermediate Artifacts](intermediate-artifacts) - The models and the text that the graph stores
- [Traceability Link Recovery](traceability-link-recovery) - The pipelines that write trace links
- [Inconsistency Detection](inconsistency-detection) - The pipeline that writes inconsistencies
