# Contributing to JUDO Spring Maven Plugin

This guide covers what you need to develop, test, and submit changes to the judo-spring-maven-plugin project.

## Prerequisites

Your development environment must meet these requirements (see the parent project's [CONTRIBUTING guide](https://github.com/BlackBeltTechnology/judo-community/blob/develop/CONTRIBUTING.adoc) for full details):

- **JDK 25** (Zulu distribution recommended, matching CI; code targets Java 21)
- **Maven 3.9.4+**
- Sufficient memory: JVM settings in `.mvn/jvm.config` allocate up to 2 GB heap

## Project Structure

This is a multi-module Maven project. The parent POM (`judo-spring-maven-plugin-parent`) aggregates three modules:

```mermaid
graph TD
    Engine["judo-spring-maven-plugin-engine<br/>OSGi bundle — infrastructure"]
    Plugin["judo-spring-maven-plugin<br/>Maven plugin — core logic"]
    Test["judo-spring-maven-plugin-test<br/>Integration tests — Spring Boot app"]

    Plugin --> Engine
    Test -.->|verifies| Plugin
```

The key source code lives in `judo-spring-maven-plugin/src/main/java/hu/blackbelt/judo/spring/maven/plugin/`:

| Class | Responsibility |
|-------|---------------|
| `TransformerWorkflowMojo` | Main Mojo entry point — orchestrates the JSL → PSM → ASM → RDBMS → SDK pipeline |
| `ArtifactResolver` | Resolves `mvn:` and `file:` URLs, extracts files from JAR/ZIP/TAR archives |
| `ResourceList` | Scans classpath URLs for resources matching a regex pattern |
| `DialectParam` | Holds per-dialect configuration (RDBMS type, Liquibase settings, trace flags) |

## Build Commands

```sh
# Full build (compile, test, install to local repo)
mvn clean install

# Run tests only
mvn clean test

# Build without tests
mvn clean package -DskipTests

# Build parent POM only (skip submodules)
mvn -DskipModules=true clean install
```

## How Tests Work

The integration test module (`judo-spring-maven-plugin-test`) exercises the plugin end-to-end:

```mermaid
sequenceDiagram
    participant Maven
    participant Plugin as TransformerWorkflowMojo
    participant JSL as Test.jsl
    participant SDK as Generated SDK
    participant Verifier as Maven Verifier

    Maven->>Plugin: generate-sources phase
    Plugin->>JSL: Parse src/main/resources/model/Test.jsl
    Plugin->>SDK: Generate DAO modules & typed accessors
    Maven->>Verifier: test phase
    Verifier->>SDK: Assert TestDaoModules.java exists
    Verifier->>SDK: Assert PersonDao class present in output
```

The test model (`Test.jsl`) defines a simple `Person` entity with `firstName`, `lastName`, and a computed `fullName` field. The Maven Verifier plugin checks that the expected generated files exist and contain the correct content.

## Submitting Issues

Before filing an issue, search the [issue tracker](https://github.com/BlackBeltTechnology/judo-spring-maven-plugin/issues) — your problem may already be reported.

When submitting a bug report, include:

- Output of `java -version` and `mvn -version`
- Your `pom.xml` or `.flattened-pom.xml` (if relevant)
- A minimal reproduction case that demonstrates the failure

A minimal reproduction lets maintainers confirm and fix bugs quickly. File new issues via the [issue form](https://github.com/BlackBeltTechnology/judo-spring-maven-plugin/issues/new/choose).

## Submitting Pull Requests

This project follows [GitHub's standard forking model](https://guides.github.com/activities/forking/). Fork the repository and submit pull requests from your fork.

> **Important:** Every commit must reference a JIRA ticket number (`JNG-xxx`). There is no commit without a ticket number.

## Git Workflow

The project uses a GitFlow-based branching model:

```mermaid
gitDiagram
    commit id: "initial"
    branch develop
    checkout develop
    commit id: "dev work"
    branch feature/JNG-123
    checkout feature/JNG-123
    commit id: "feature"
    checkout develop
    merge feature/JNG-123
    branch release/1.0
    checkout release/1.0
    commit id: "stabilize"
    checkout master
    merge release/1.0 id: "v1.0"
    checkout develop
    merge release/1.0
```

| Branch Pattern | Purpose |
|---------------|---------|
| `develop` | Latest development sources of the active version |
| `feature/JNG-xxx_summary` | New features, branched from `develop` |
| `release/x.y` | Release stabilization branches |
| `bugfix/JNG-xxx_summary` | Bug fixes on release branches (must be forward-ported) |
| `support/JNG-xxx_summary` | Minor changes on release branches |
| `hotfix/JNG-xxx_summary` | Urgent fixes applied to both release and `master` |
| `master` | Latest released sources |

### Version Numbering

Version numbers follow semantic versioning with these rules:

- **Feature branches**: do not change version numbers
- **Release branches**: 2nd version number incremented on `develop` when the release branch is created
- **Bugfix branches**: no version change (applied during pre-release testing)
- **Support branches**: 3rd version number incremented when started
- **Hotfix branches**: 4th version number incremented when started
