# ARDoCo - Automating Requirements and Documentation Comprehension

[![Maven Verify](https://github.com/ardoco/ardoco/actions/workflows/verify.yml/badge.svg?branch=main)](https://github.com/ardoco/ardoco/actions/workflows/verify.yml)
[![Maven](https://maven-badges.sml.io/sonatype-central/io.github.ardoco/parent/badge.svg)](https://maven-badges.sml.io/sonatype-central/io.github.ardoco/parent)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=ArDoCo_ArDoCo&metric=alert_status)](https://sonarcloud.io/dashboard?id=ArDoCo_ArDoCo)
[![Latest Release](https://img.shields.io/github/release/ardoco/ardoco.svg)](https://github.com/ardoco/ardoco/releases/latest)
[![DOI](https://zenodo.org/badge/DOI/10.5281/zenodo.18505529.svg)](https://doi.org/10.5281/zenodo.18505529)

The goal of the ARDoCo project is to connect architecture documentation and models with Traceability Link Recovery (TLR) while identifying missing or deviating elements (inconsistencies).
An element can be any representable item of the model, like a component or a relation.
To do so, we first create trace links and then make use of them and other information to identify inconsistencies.

Our recent approaches, such as [LiSSA](https://ardoco.de/approaches/lissa/), leverage Large Language Models (LLMs) and Information Retrieval (IR) to enable more generic and effective traceability link recovery across various artifact types.

ARDoCo is actively developed by researchers of the _[Modelling for Continuous Software Engineering (MCSE) group](https://mcse.kastel.kit.edu)_ of _[KASTEL - Institute of Information Security and Dependability](https://kastel.kit.edu)_ at the [KIT](https://www.kit.edu).

**Website**: [ardoco.de](https://ardoco.de)

This repository contains the framework and the approaches.
As such, there is the definition of our pipeline and the data handling as well as the definitions for the various pipeline steps, inputs, outputs, etc.

For more information about the setup, the project structure, or the architecture, please have a look at the [Wiki](https://github.com/ardoco/ardoco/wiki).

## Command-Line Interface

The approaches can be run from the command line with the executable jar attached to each [release](https://github.com/ardoco/ardoco/releases/latest); see the [CLI documentation](https://github.com/ardoco/ardoco/wiki/CLI).

## Additional Resources

* [Approaches](https://ardoco.de/approaches/) - Overview of different approaches including LiSSA
* [Publications](https://ardoco.de/publications/) - Research papers and presentations
* [People](https://ardoco.de/people/) - Team members and contributors

## Maven

```xml

<dependencies>
	<dependency>
		<groupId>io.github.ardoco</groupId>
		<artifactId>parent</artifactId> <!-- or any other subproject -->
		<version>VERSION</version>
	</dependency>
</dependencies>
```

### Snapshots

Releases are on Maven Central. Development versions (`-SNAPSHOT`) are published to the public package registry of the [ARDoCo mirror group on gitlab.kit.edu](https://gitlab.kit.edu/kit/kastel/sdq/research-projects/ardoco). Projects that use `io.github.ardoco:parent` as their parent resolve them automatically; otherwise add the repository:

```xml
<repositories>
	<repository>
		<id>ardocoSnapshots</id>
		<url>https://gitlab.kit.edu/api/v4/groups/253644/-/packages/maven</url>
		<releases>
			<enabled>false</enabled>
		</releases>
		<snapshots>
			<enabled>true</enabled>
		</snapshots>
	</repository>
</repositories>
```

To deploy a snapshot, configure a GitLab personal or group access token with `api` access in `~/.m2/settings.xml` (for a deploy token with `write_package_registry`, use the header `Deploy-Token` instead of `Private-Token`):

```xml
<server>
	<id>ardocoSnapshots</id>
	<configuration>
		<httpHeaders>
			<property>
				<name>Private-Token</name>
				<value>${env.GITLAB_TOKEN}</value>
			</property>
		</httpHeaders>
	</configuration>
</server>
```

and run

```shell
mvn -Pdeployment -DskipTests -Dgpg.skip package deploy:deploy -DaltDeploymentRepository=ardocoSnapshots::https://gitlab.kit.edu/api/v4/projects/203206/packages/maven
```

Alternatively, run the [Deploy Snapshot](https://github.com/ardoco/ardoco/actions/workflows/deploy-snapshot.yml) workflow for a branch. It only deploys `-SNAPSHOT` versions and needs the secret `GITLAB_SNAPSHOT_TOKEN`, a group deploy token with `write_package_registry`.
