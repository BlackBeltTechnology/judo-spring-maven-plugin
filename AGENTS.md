# judo-spring-maven-plugin — module agent doctrine

## Module purpose

`judo-spring-maven-plugin` is a **Maven plugin** (packaging `maven-plugin`,
artifact `hu.blackbelt.judo:judo-spring-maven-plugin`) that runs the JUDO model
pipeline inside a consuming project's build, so a Spring Boot application can be
compiled directly from a JSL domain model.

**Goal: `transformerWorkflow`** — the single goal, declared by
`@Mojo(name = "transformerWorkflow", requiresProject = true, defaultPhase = LifecyclePhase.GENERATE_SOURCES, requiresDependencyResolution = ResolutionScope.RUNTIME)`
on `TransformerWorkflowMojo`. It therefore binds by default to
**`generate-sources`** (it must run before `compile`), refuses to run outside a
project, and forces runtime-scope dependency resolution because it inspects the
consuming project's classpath (that is how the RDBMS dialect is detected).

`src/main/resources/META-INF/plexus/components.xml` additionally registers a
custom Plexus `Lifecycle` with id **`judo-spring`**, whose `generate-sources`
phase is bound to
`hu.blackbelt.judo:judo-spring-maven-plugin:${project.version}:transformerWorkflow`
— that is what lets a packaging type adopt the goal without an explicit
`<execution>`. `src/main/resources/META-INF/m2e/lifecycle-mapping-metadata.xml`
tells Eclipse m2e to *execute* the goal on incremental builds and on
configuration (`runOnIncremental`/`runOnConfiguration` both `true`) rather than
ignore it, so the IDE sees generated sources.

**Required parameters.** Maven injects four `readonly, required = true`
parameters the goal cannot run without: `${project}` (`MavenProject`),
`${repositorySystemSession}` (`RepositorySystemSession`),
`${project.remoteProjectRepositories}` (`List<RemoteRepository>`), plus
`${plugin}` (`PluginDescriptor`, readonly); `RepositorySystem` and
`MavenProjectHelper` arrive as `@Component`. Every *user-facing* parameter is
optional because each carries a default — the defaults are the contract:

| Parameter | Default |
|---|---|
| `sources` | `${project.basedir}/src/main/resources/model` |
| `destination` | `${project.basedir}/target/generated-sources/model` |
| `srcModelTarget` | `${project.basedir}/target/classes/model` |
| `liquibaseFile` | `${project.basedir}/target/classes/db/changelog/db.changelog-master.yaml` |
| `modelVersion` | `${project.version}` |
| `sdkPackagePrefix` | `${project.groupId}` |
| `scanDependencies`, `generateOptionalTypes`, `runInParallel`, `enableMetrics`, `saveModels` | `true` |
| `validateModels` | `false` |
| `sdkTemplateCartridges` | the four `mvn:hu.blackbelt.judo.generator:judo-psm-generator-sdk-core-{common,api,impl,spring}` cartridges |
| `modelNames`, `dialects`, `sdkOutputDirectory`, `sdkTemplateHelpers`, `sdkTemplateParameters`, `sdkTemplateContextAccessor`, `sdkTemplateActors` | empty / unset |

Per-step skips are exposed as `ignoreJsl2Psm`, `ignoreJsl2PsmTrace`,
`ignorePsm2Asm`, `ignorePsm2AsmTrace`, `ignorePsm2Measure`,
`ignorePsm2MeasureTrace`, `ignoreAsm2Rdbms`, `ignoreAsm2RdbmsTrace`,
`ignoreRdbms2Liquibase`, `ignoreAsm2Expression`, `ignoreAsm2Query` — the `*Trace`
flags default to `true` (traces are opt-in), the transformation flags to `false`
except `ignoreAsm2RdbmsTrace`. `ignoreAsm2Query` (property `ignoreAsm2Query`,
default `false`) is passed to `DefaultWorkflowSetupParameters.ignoreAsm2Query`;
unset → `<name>-query.model` is saved to `destination`, `true` → no query model.
See change: persisted-query-model.

**What the goal does.** It transforms JSL → PSM → ASM → RDBMS → Liquibase
changelogs, then generates typed SDK code (DAO modules, API interfaces,
implementations, Spring configuration) with Handlebars from the resolved
cartridge artifacts. Multiple database dialects (HSQLDB, PostgreSQL) get their
own RDBMS schema and Liquibase migration. Models are resolved from local sources
and from Maven dependencies, extracting entries out of JAR/ZIP/TAR archives.

**Repository:** BlackBeltTechnology/judo-spring-maven-plugin ·
**License:** EPL-2.0 (dual: `SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0`) ·
**Java:** 21 bytecode, built on JDK 25 · **Maven:** 3.9.4+ with `flatten-maven-plugin` CI-friendly versioning.

## Reactor map

Root `pom.xml` (`judo-spring-maven-plugin-parent`) is an aggregator declaring
three `<modules>`, in reactor order.

| Reactor module | What it contributes |
|---|---|
| `judo-spring-maven-plugin-engine` | Built first as an OSGi bundle so the plugin module can depend on it: it exists to carry the engine-side transitive dependency closure and the Epsilon transformation scripts into the plugin's classpath. Its Java content is a single placeholder type — the bundle's payload is its dependencies and resources, not its code. |
| `judo-spring-maven-plugin` | The plugin itself, packaging `maven-plugin`; `maven-plugin-plugin` 3.15.1 generates the descriptor. Holds `TransformerWorkflowMojo` (the goal above), an artifact resolver for the `mvn:` URL scheme, a `DialectParam` config bean exposing per-dialect `rdbms`/`liquibase`/`asm2rdbmsTrace` output paths, and a classpath resource scanner used to enumerate model files inside dependency archives. Ships the m2e lifecycle mapping and the `judo-spring` Plexus lifecycle described above. |
| `judo-spring-maven-plugin-test` | Packaging `jar`; the end-to-end proof. A Spring Boot application is built from a sample JSL model under `src/main/resources/model`, and `maven-verifier-plugin` asserts — via the module's `verification.xml` — that specific generated SDK files exist and contain the expected class references. This is an integration harness, not a unit-test module. A second `transformerWorkflow` execution (`test-judo-spring-maven-plugin-ignore-asm2query`, model `NoQuery` from `src/test/model-no-query/NoQuery.jsl`, `ignoreAsm2Query=true`, destination `target/ignore-asm2query/model`) plus `IgnoreAsm2QueryTest` prove the default run saves `Test-query.model` and the ignore run saves no `*-query.model` (TP-7). See change: persisted-query-model. |

`docs/` holds the AsciiDoc plugin reference (`docs/pages/judo-spring-maven-plugin.adoc`
is the full parameter reference). `.github/workflows/` holds CI. `.mvn/` holds
the wrapper, `extensions.xml` (Wagon, buildtime, profile activator) and
`jvm.config`.

## Build commands

```sh
mvn clean install                          # Full build with install
mvn clean test                             # Run all tests
mvn clean package -DskipTests              # Build without tests
mvn -DskipModules=true clean install       # Parent POM only (skip submodules)
```

A `mvnw`/`mvnw.cmd` wrapper is present at the repository root and may be used in
place of system Maven. JVM settings live in `.mvn/jvm.config`:
`-Xms1024m -Xmx2048m -Dfile.encoding=UTF-8 -Djansi.force=true`. Test logging is
configured by the repo-root `logback-test.xml` (INFO, console appender).

### Maven profiles

| Profile | Purpose |
|---------|---------|
| `modules` | Enables multi-module build (active by default unless `-DskipModules=true`) |
| `sign-artifacts` | GPG signing of artifacts via sign-maven-plugin |
| `release-dummy` | Deploy to local `/tmp/` directory for testing |
| `release-judong` | Deploy to JUDO Nexus (`nexus.judo.technology`) |
| `release-central` | Deploy to Maven Central via Sonatype OSSRH |
| `generate-github-asciidoc-diagrams` | Generate PlantUML diagrams from `.github/` AsciiDoc files |
| `update-source-code-license` | Add/update EPL-2.0 license headers on all source files |

## Technology stack

### Core
- **Eclipse Xtext** — JSL language parsing and model loading
- **Eclipse EMF/XSD/XMI** — model representation and serialization (Eclipse Platform BOM 4.18)
- **JUDO Tatami JSL Workflow** — orchestrates JSL→PSM→ASM→RDBMS
- **JUDO PSM Generator SDK Core** — Handlebars-based SDK generation (common, api, impl, spring cartridges)
- **Handlebars 4.4.0** — template engine
- **Google Guice 5.1.0** — DI in the generator infrastructure
- **Apache Commons Compress 1.20** — JAR/ZIP/TAR/BZ2 handling for artifact extraction
- **Lombok 1.18.48** — `@Builder`, `@Slf4j`, `@SneakyThrows`, `@NonNull`, `@AllArgsConstructor`
- Maven APIs: `maven-plugin-api`, `maven-plugin-annotations`, `maven-core`,
  `maven-project`, `maven-artifact`

### Build & quality
- **Maven 3.9.4+** with `flatten-maven-plugin` 1.7.0 for `${revision}` versioning
- **JaCoCo 0.8.16**, **SonarQube** (develop branch only, `sonar-maven-plugin` 3.9.1)
- **Maven Surefire 3.2.5**, **Maven Plugin Plugin 3.15.1** (descriptor generation)
- **Lombok Maven Plugin 1.18.20.0** — delombok for Javadoc
- `maven-compiler-plugin` — `<release>21</release>` and `<proc>full</proc>` in root `pluginManagement`; JDK 23+ skips Lombok without `proc`. Do not use property `maven.compiler.release`: `maven-javadoc-plugin` reads it and fails

### Runtime (test module)
- **Spring Boot 3.5.0** / **Spring Framework 6.2.7**
- **HSQLDB** and **PostgreSQL** drivers for multi-dialect testing
- **JUDO Runtime Core** — DAO runtime for generated code

## Development environment

**Required:** JDK 25 (Zulu distribution recommended, matching CI),
Maven 3.9.4+, at least 2 GB heap (set in `.mvn/jvm.config`).

**Recommended:** JIRA access for issue tracking (`JNG-xxx` ticket numbers are
required in commits) and familiarity with Eclipse EMF/Xtext for model changes.

## Important notes

1. `TransformerWorkflowMojo` is the plugin's only entry point and binds to
   `generate-sources` — it runs before compilation.
2. **Database dialect detection is automatic** — the goal scans the consuming
   project's dependencies for HSQLDB/PostgreSQL drivers and generates
   accordingly; that is why the Mojo declares
   `requiresDependencyResolution = RUNTIME`.
3. SDK generation uses four template cartridge artifacts (common, api, impl,
   spring) from `judo-psm-generator-sdk-core`, resolved as Maven dependencies
   and extracted at build time.
4. **Custom URL scheme:**
   `mvn:groupId:artifactId[:extension:classifier]:version[!path/in/archive]` —
   the `!` suffix selects one entry inside the resolved archive.
5. All JUDO dependency versions use timestamped develop snapshots (e.g.
   `1.0.3.20260202_143742_4fcc7161_develop`) managed in the parent POM
   properties.
6. The test module uses `maven-verifier-plugin` (not just JUnit) to assert that
   specific generated files exist and contain expected class references.
7. License headers are dual-licensed:
   `SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0`.
8. **Path note:** this module lives at `spring/judo-spring-maven-plugin` in the
   judo-ng monorepo. An earlier project doc placed it under `tools/` — that is
   wrong; do not follow it.

## Code instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Git workflow

- **Main branch:** `develop`
- **Release branch:** `master` (latest released stable sources)
- **Versioning:** CI-friendly `${revision}` property — on develop
  `major.minor.qualifier.YYYYMMDD_commitId_branch`; on release the version from
  `pom.xml`
- **Branching:** GitFlow — `feature/JNG-xxx`, `release/x.y`, `bugfix/JNG-xxx`,
  `hotfix/JNG-xxx`, `support/JNG-xxx`
- **Commit rule:** every commit must reference a JIRA ticket (`JNG-xxx`)

## Related documentation

- [README.md](README.md) — project overview and quick-start
- [CONTRIBUTING.md](CONTRIBUTING.md) — development setup, branching, PR submission
- [.github/CIFLOW.md](.github/CIFLOW.md) — CI/CD workflow documentation with diagrams
- [docs/pages/judo-spring-maven-plugin.adoc](docs/pages/judo-spring-maven-plugin.adoc) — full plugin parameter reference
- [RELEASE-NOTES.md](RELEASE-NOTES.md) — release history

<!-- dox-doctrine -->
## Documentation Update Protocol (WRITE discipline)

Per-directory `AGENTS.md` files form a tree. Each directory `AGENTS.md` is the
per-file record for the files in that directory. This module-root `AGENTS.md`
holds doctrine + architecture pointers only — never a per-file index.

**Keep the root lean.** This file loads into every agent turn — every byte costs
tokens on every turn. A verbose root file buries the rules the model must follow
(signal dilution) and measurably degrades adherence; a lean file keeps doctrine
salient. Default assumption: your update does NOT belong in the root — route it
by the table below.

**Route every doc update by kind:**

| Kind of update | Goes in |
|---|---|
| New file in a directory, or its per-file detail / change history | Nearest directory `AGENTS.md`. Add a `` | `<basename>` | <purpose> | `` row, path-alphabetical. |
| Data flow, protocol, architecture rationale | `docs/architecture.md` or a `docs/<topic>.md` |
| End-user / developer setup | `README.md` |
| Cross-cutting rule every agent needs every turn (rare) | this module-root `AGENTS.md` |

**Read before editing (chain walk).** Before editing a file, read the nearest
`AGENTS.md` chain root→leaf so you know the file's recorded purpose, contracts,
and change history. Do not edit blind.

**Update after editing (closeout pass).** After changing a file, update its row
in the nearest directory `AGENTS.md`: find the file's row, update its purpose in
place; if absent, add it in path-alphabetical order. New directory → scaffold
its `AGENTS.md`. One row per file. The purpose carries a one-line summary, key
exported symbols, contracts/invariants, and `See change: <id>` history.

**Row style (caveman).** Short declarative fragments. Drop articles. Subject →
verb → object, present tense. One fact per row. Prefer concrete tokens (paths,
symbols, env vars) over prose. Keep identifiers verbatim.

**Size rule — split an over-large directory `AGENTS.md` file-based.** pi
auto-injects a directory `AGENTS.md` on every turn when cwd sits at/below it, so
an over-large directory `AGENTS.md` is not supported. Split it file-based: a row
exceeding the length threshold promotes to a per-file `<File>.AGENTS.md`
sidecar carrying that file's full detail (including every `See change:`). The
sidecar is pull-only — its name is not `AGENTS.md`, so pi never auto-injects it
— yet it stays search-indexed (`agents` doc_type). The directory `AGENTS.md`
keeps a one-line summary plus a `→ see `<File>.AGENTS.md`` pointer. Rows within
the threshold stay verbatim (lossless).

## Finding docs (READ discipline)

`kb_*` tools are faster and cheaper than raw search — they return a one-line
purpose + key exports per file, not raw bytes. **This fires on the ACTION, not
the intent** — before you `grep`/`rg` for a symbol, `cat`/read a file to learn
what it does, or chase an import, the kb call goes first. It fires **even
mid-task when you already know the file**; knowing the file does not exempt you.
When your reflex is the left column, run the right column instead:

| You're about to… | Do this FIRST instead |
|---|---|
| `grep -rn "SymbolName" src/` — find where a fn / type / const lives | `kb_search --doc-type agents "SymbolName"` — tree indexes key exports per file |
| `grep -rn "feature\|topic" src/` — how does X work / where's X handled | `kb_search "feature topic"` |
| `cat` / read a file just to learn its purpose before editing | `kb agents <path>` — one-line purpose + exports + change history |
| chase imports / callers across files | `kb_neighbors <path\|heading>` |
| read one doc section in full | `kb_get <path> <section>` |

**Fall-through (explicit):** if the kb call returns nothing relevant, `rg` /
source read is allowed — then add the missing directory `AGENTS.md` row per the
WRITE discipline. kb does NOT replace grep; it goes first.

<!-- dox-check -->
## Pull request check for `AGENTS.md` rows

Which files need a row: files in a directory that has an `AGENTS.md`. Files in the repository root need none, and files
in an existing directory without an `AGENTS.md` need none until it gets one; never add them to this file. A new source
directory gets its own `AGENTS.md`. Without the `kb_*` tools, search with `rg` and read the files directly.

`.github/workflows/dox.yml` reports on a pull request: a changed file whose row was not updated, a deleted file that still
has a row, and in `src/` also a new file without a row, a new directory without an `AGENTS.md`, and a new row that
names a missing file. It does not ask for changes to `pom.xml` rows. With `--mode warn` in the workflow it only reports, with `--mode fail` it fails the pull request.
Run it before you push: `python3 .github/scripts/check-dox.py --base origin/develop` (`origin/master` in a repository
without `develop`).

Rows still right after the change? End a commit message with an empty line and then this line:
`Dox-Unchanged: <reason>`
It counts for every unchanged row of the pull request, so read them all first.
