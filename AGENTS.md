# JUDO Spring Maven Plugin - Project Documentation

## Project Overview


**Repository:** BlackBeltTechnology/judo-spring-maven-plugin
**License:** Eclipse Public License 2.0 (EPL-2.0)
**Java Version:** 21
**Build System:** Maven 3.9.4+ with flatten-maven-plugin for CI-friendly versioning

1. A Maven plugin that transforms JUDO Specification Language (JSL) domain models into Spring Boot application code during `generate-sources` phase
2. Executes a multi-step model pipeline: JSL → PSM (Platform-Specific Model) → ASM (Architecture Specific Model) → RDBMS → Liquibase changelogs
3. Generates typed SDK code (DAO modules, API interfaces, implementations, Spring configuration) using Handlebars templates from configurable cartridge artifacts
4. Supports multiple database dialects (HSQLDB, PostgreSQL) with per-dialect RDBMS schema and Liquibase migration generation
5. Resolves models from local sources and Maven dependencies, with artifact extraction from JAR/ZIP/TAR archives

## Code Instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Directory Structure

```
judo-spring-maven-plugin-parent/
├── judo-spring-maven-plugin/           # Maven plugin (main module)
│   └── src/main/java/.../plugin/       # TransformerWorkflowMojo, ArtifactResolver, etc.
├── judo-spring-maven-plugin-engine/    # OSGi bundle (infrastructure)
│   └── src/main/java/.../engine/       # PlaceHolder.java
├── judo-spring-maven-plugin-test/      # Integration test project
│   ├── src/main/java/.../test/         # TestApplication.java (Spring Boot)
│   ├── src/main/resources/model/       # Test.jsl (sample model)
│   └── src/test/java/.../test/         # TestApplicationTest.java
├── docs/                               # AsciiDoc documentation & plugin reference
├── .github/workflows/                  # CI/CD GitHub Actions
├── .mvn/                               # Maven wrapper & JVM config
└── pom.xml                             # Parent POM (aggregator)
```

## Core Modules

### Plugin Layer

| Module | Type | Purpose |
|--------|------|---------|
| `judo-spring-maven-plugin/` | maven-plugin | Main plugin containing `TransformerWorkflowMojo` — orchestrates the full JSL-to-SDK transformation pipeline, resolves artifacts, scans resources |

### Infrastructure Layer

| Module | Type | Purpose |
|--------|------|---------|
| `judo-spring-maven-plugin-engine/` | OSGi bundle | Placeholder for engine infrastructure dependencies and Epsilon transformation scripts |

### Test Layer

| Module | Type | Purpose |
|--------|------|---------|
| `judo-spring-maven-plugin-test/` | jar | Integration tests with a Spring Boot application exercising the plugin against a sample `Test.jsl` model; verified with maven-verifier-plugin |

## Technology Stack

### Core Technologies
- **Eclipse Xtext** — JSL language parsing and model loading
- **Eclipse EMF/XSD/XMI** — Model representation and serialization (via Eclipse Platform BOM 4.18)
- **JUDO Tatami JSL Workflow** — Orchestrates the model transformation pipeline (JSL→PSM→ASM→RDBMS)
- **JUDO PSM Generator SDK Core** — Handlebars-based code generation for SDK output (common, api, impl, spring cartridges)
- **Handlebars 4.4.0** — Template engine for source code generation
- **Google Guice 5.1.0** — Dependency injection in generator infrastructure
- **Apache Commons Compress 1.20** — Archive handling (JAR, ZIP, TAR, BZ2) for artifact extraction
- **Lombok 1.18.34** — `@Builder`, `@Slf4j`, `@SneakyThrows`, `@NonNull`, `@AllArgsConstructor` used throughout

### Build & Quality
- **Maven 3.9.4+** with flatten-maven-plugin 1.7.0 for `${revision}`-based CI-friendly versioning
- **JaCoCo 0.8.12** — Code coverage analysis
- **SonarQube** — Static analysis (develop branch only, via sonar-maven-plugin 3.9.1)
- **Maven Surefire 3.2.5** — Test execution
- **Maven Plugin Plugin 3.15.1** — Plugin descriptor generation
- **Lombok Maven Plugin 1.18.20.0** — Delombok for Javadoc generation

### Runtime (Test Module)
- **Spring Boot 3.5.0** / **Spring Framework 6.2.7**
- **HSQLDB** and **PostgreSQL** drivers for multi-dialect testing
- **JUDO Runtime Core** — DAO runtime for generated code

## Build Commands

```sh
mvn clean install                          # Full build with install
mvn clean test                             # Run all tests
mvn clean package -DskipTests              # Build without tests
mvn -DskipModules=true clean install       # Parent POM only (skip submodules)
```

> **Note:** No `mvnw` wrapper script is present. Use system Maven. JVM settings are in `.mvn/jvm.config`: `-Xms1024m -Xmx2048m -Dfile.encoding=UTF-8 -Djansi.force=true`.

### Maven Profiles

| Profile | Purpose |
|---------|---------|
| `modules` | Enables multi-module build (active by default unless `-DskipModules=true`) |
| `sign-artifacts` | GPG signing of artifacts via sign-maven-plugin |
| `release-dummy` | Deploy to local `/tmp/` directory for testing |
| `release-judong` | Deploy to JUDO Nexus (`nexus.judo.technology`) |
| `release-central` | Deploy to Maven Central via Sonatype OSSRH |
| `generate-github-asciidoc-diagrams` | Generate PlantUML diagrams from `.github/` AsciiDoc files |
| `update-source-code-license` | Add/update EPL-2.0 license headers on all source files |

## Key Configuration Files

| File | Purpose |
|------|---------|
| `pom.xml` | Parent POM — defines all dependency versions, profiles, and plugin management |
| `.mvn/jvm.config` | JVM heap and encoding settings for Maven builds |
| `.mvn/extensions.xml` | Maven extensions (Wagon, buildtime, profile activator) |
| `logback-test.xml` | Logging configuration for test execution (INFO level, console appender) |
| `judo-spring-maven-plugin-test/src/main/resources/model/Test.jsl` | Sample JSL model used in integration tests |
| `judo-spring-maven-plugin-test/verification.xml` | Maven verifier rules — asserts generated SDK files exist with expected content |
| `docs/pages/judo-spring-maven-plugin.adoc` | Comprehensive plugin parameter reference documentation |

## Development Environment

**Required:**
- Java 21 JDK (Zulu distribution recommended, matching CI)
- Maven 3.9.4+
- At least 2 GB heap space (configured in `.mvn/jvm.config`)

**Recommended:**
- JIRA access for issue tracking (`JNG-xxx` ticket numbers required in commits)
- Familiarity with Eclipse EMF/Xtext for model-related changes

## Git Workflow

- **Main Branch:** `develop`
- **Release Branch:** `master` (latest released stable sources)
- **Versioning:** CI-friendly `${revision}` property — on develop: `major.minor.qualifier.YYYYMMDD_commitId_branch`; on release: version from pom.xml
- **Branching:** GitFlow model — `feature/JNG-xxx`, `release/x.y`, `bugfix/JNG-xxx`, `hotfix/JNG-xxx`, `support/JNG-xxx`
- **Commit rule:** Every commit must reference a JIRA ticket (`JNG-xxx`)

## Important Notes

1. The plugin's main entry point is `TransformerWorkflowMojo` which binds to Maven's `generate-sources` phase — it runs before compilation
2. Database dialect detection is automatic: the plugin scans project dependencies for HSQLDB/PostgreSQL drivers and generates accordingly
3. SDK code generation uses four template cartridge artifacts (common, api, impl, spring) from `judo-psm-generator-sdk-core` — these are resolved as Maven dependencies and extracted at build time
4. The `ArtifactResolver` supports a custom URL scheme: `mvn:groupId:artifactId[:extension:classifier]:version[!path/in/archive]`
5. All JUDO dependency versions use timestamped develop snapshots (e.g., `1.0.3.20260202_143742_4fcc7161_develop`) managed in the parent POM properties
6. The test module uses maven-verifier-plugin (not just JUnit) to assert that specific generated files exist and contain expected class references
7. License headers use dual licensing: `SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0`

## Related Documentation

- [README.md](README.md) — Project overview and quick-start
- [CONTRIBUTING.md](CONTRIBUTING.md) — Development setup, branching, and PR submission guidelines
- [.github/CIFLOW.md](.github/CIFLOW.md) — CI/CD workflow documentation with diagrams
- [docs/pages/judo-spring-maven-plugin.adoc](docs/pages/judo-spring-maven-plugin.adoc) — Full plugin parameter reference
