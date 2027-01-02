# judo-spring-maven-plugin

A Maven plugin for Spring Boot applications that transforms JUDO Specification Language (JSL) domain models into persistence DAOs, typed SDK classes, and database migration scripts (Liquibase). It orchestrates a multi-step model transformation pipeline at build time, generating all the boilerplate needed to wire a JSL-defined domain into a running Spring Boot application.

## What It Does

1. **Parses JSL models** from your `src/main/resources/model/` directory (and optionally from classpath dependencies)
2. **Transforms models** through a pipeline: JSL → PSM → ASM → RDBMS → Liquibase
3. **Generates Spring SDK code** (DAO modules, typed accessors, API interfaces) using Handlebars templates
4. **Produces Liquibase changelogs** for each configured database dialect (HSQLDB, PostgreSQL)

All of this happens automatically during Maven's `generate-sources` phase.

## Module Structure

This project has three modules managed by the parent POM:

```mermaid
graph TD
    Parent["judo-spring-maven-plugin-parent<br/>(POM aggregator)"]
    Engine["judo-spring-maven-plugin-engine<br/>(OSGi bundle)"]
    Plugin["judo-spring-maven-plugin<br/>(Maven plugin)"]
    Test["judo-spring-maven-plugin-test<br/>(Integration tests)"]

    Parent --> Engine
    Parent --> Plugin
    Parent --> Test
    Plugin --> Engine
    Test -.->|exercises| Plugin
```

| Module | Packaging | Purpose |
|--------|-----------|---------|
| `judo-spring-maven-plugin-engine` | OSGi bundle | Infrastructure placeholder for engine dependencies and Epsilon transformation scripts |
| `judo-spring-maven-plugin` | maven-plugin | The actual Maven plugin containing `TransformerWorkflowMojo`, artifact resolution, and resource scanning |
| `judo-spring-maven-plugin-test` | jar | Integration test project with a Spring Boot app and a sample `Test.jsl` model to verify generation end-to-end |

## Transformation Pipeline

The plugin's core class, `TransformerWorkflowMojo`, executes this pipeline for each JSL model:

```mermaid
flowchart LR
    JSL["JSL files<br/>(Xtext)"] --> PSM["PSM<br/>Platform-Specific Model"]
    PSM --> ASM["ASM<br/>Abstract Semantic Model"]
    PSM --> Measure["Measure<br/>Metrics model"]
    ASM --> Expr["Expression<br/>definitions"]
    ASM --> RDBMS["RDBMS<br/>(per dialect)"]
    RDBMS --> LB["Liquibase<br/>changelogs"]
    PSM --> SDK["SDK<br/>Spring source code"]
```

Individual steps can be skipped via plugin parameters (`ignoreJsl2Psm`, `ignorePsm2Asm`, etc.).

## Key Plugin Parameters

| Parameter | Default | Description |
|-----------|---------|-------------|
| `sources` | `src/main/resources/model` | Directories containing `.jsl` files |
| `destination` | `target/generated-sources/model` | Output for intermediate models |
| `sdkOutputDirectory` | `target/generated-sources/model/sdk` | Output for generated Java code |
| `sdkPackagePrefix` | `${project.groupId}` | Base Java package for generated SDK |
| `dialects` | auto-detected from dependencies | Database dialects (hsqldb, postgresql) |
| `sdkTemplateCartridges` | core common/api/impl/spring | Handlebars template packages |
| `scanDependencies` | `false` | Discover JSL models from classpath |
| `runInParallel` | `true` | Parallel transformation steps |
| `validateModels` | `false` | Validate JSL models before processing |

For full parameter reference, see `docs/pages/judo-spring-maven-plugin.adoc`.

## Build Commands

```sh
mvn clean install          # Full build with install
mvn clean test             # Run all tests
mvn clean package -DskipTests   # Build without tests
mvn -DskipModules=true clean install  # Parent POM only
```

> **Note:** Build with JDK 25; the code targets Java 21. JVM options are configured in `.mvn/jvm.config` (`-Xms1024m -Xmx2048m`).

## Key Dependencies

```mermaid
graph LR
    subgraph "JUDO Meta Models"
        JSL["judo-meta-jsl"]
        PSM["judo-meta-psm"]
        ASM["judo-meta-asm"]
        RDBMS["judo-meta-rdbms"]
        LQ["judo-meta-liquibase"]
        EXPR["judo-meta-expression"]
    end
    subgraph "Transformation & Generation"
        Tatami["judo-tatami-jsl-workflow"]
        GenSDK["judo-psm-generator-sdk-core"]
    end
    subgraph "Infrastructure"
        Xtext["Eclipse Xtext"]
        EMF["Eclipse EMF"]
        HBS["Handlebars 4.4"]
        Guice["Google Guice 5.1"]
    end

    Plugin["judo-spring-maven-plugin"] --> Tatami
    Plugin --> GenSDK
    Tatami --> JSL
    Tatami --> PSM
    Tatami --> ASM
    Tatami --> RDBMS
    Tatami --> LQ
    GenSDK --> HBS
    JSL --> Xtext
    PSM --> EMF
```

## License

Eclipse Public License 2.0 — see [LICENSE](LICENSE) for details.
