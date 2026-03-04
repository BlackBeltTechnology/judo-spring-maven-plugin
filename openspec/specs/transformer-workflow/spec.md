# Transformer Workflow Specification

## Purpose

The `TransformerWorkflowMojo` is the main Maven plugin entry point that orchestrates the complete JSL model transformation pipeline — parsing JSL files, running model-to-model transformations (JSL→PSM→ASM→RDBMS→Liquibase), and generating Spring SDK source code using Handlebars templates.

## Architecture

The core class `TransformerWorkflowMojo` extends Maven's `AbstractMojo` and is annotated with `@Mojo(name = "transformerWorkflow", defaultPhase = GENERATE_SOURCES)`. It depends on:
- `ArtifactResolver` for resolving Maven artifacts and extracting files from archives
- `ResourceList` for classpath scanning of JSL source files
- `JslParser` (from judo-meta-jsl) for Xtext-based JSL parsing
- `DefaultWorkflow` (from judo-tatami-jsl-workflow) for the transformation pipeline
- `PsmGenerator` (from judo-psm-generator-sdk-core) for Handlebars-based code generation

Key configuration parameters are exposed as `@Parameter` fields: `sources`, `destination`, `dialects`, `sdkPackagePrefix`, `sdkTemplateCartridges`, `sdkTemplateHelpers`, `sdkTemplateContextAccessor`, `modelNames`, `scanDependencies`, and various `ignore*` flags for skipping pipeline steps.

## Requirements

### Requirement: JSL File Resolution

The plugin SHALL resolve JSL source files from configured local directories and optionally from classpath dependencies.

#### Scenario: Local source directory scanning
- **GIVEN** `sources` parameter is set to `src/main/resources/model`
- **WHEN** the plugin executes
- **THEN** all `*.jsl` files in the directory are discovered via `ResourceList.getResources()` and passed to `JslParser.loadJslFromFile()`

#### Scenario: Dependency scanning enabled
- **GIVEN** `scanDependencies` is `true`
- **WHEN** the plugin resolves JSL files
- **THEN** the classpath (project compile classpath + plugin dependencies) is scanned for files matching `.*\.jsl$`, excluding files under `srcModelTarget`

#### Scenario: No JSL files found
- **GIVEN** no JSL files exist in sources or dependencies
- **WHEN** the plugin executes
- **THEN** a warning "No JSL files presented to process" is logged and execution completes without error

### Requirement: Model Declaration Selection

The plugin SHALL determine which model declarations to process based on the `modelNames` parameter or automatic root detection.

#### Scenario: Explicit model names
- **GIVEN** `modelNames` parameter contains `["Test"]`
- **WHEN** the plugin calculates effective models
- **THEN** only the `Test` model declaration is processed

#### Scenario: Automatic root model detection
- **GIVEN** `modelNames` is not specified
- **WHEN** the plugin calculates effective models
- **THEN** `JslParser.getRootModelDeclarations()` is called and all root models are processed

#### Scenario: Single model sets judo-model-name property
- **GIVEN** `modelNames` is not specified and exactly one root model exists
- **WHEN** the plugin calculates effective models
- **THEN** the Maven project property `judo-model-name` is set to that model's name

### Requirement: JSL Validation

The plugin SHALL validate parsed JSL models for errors before running transformations.

#### Scenario: Model has validation errors
- **GIVEN** a JSL model with syntax or semantic errors
- **WHEN** the plugin calls `checkErrors()`
- **THEN** a `MojoExecutionException` wrapping `JslParseException` is thrown, containing all `Severity.ERROR` issues

#### Scenario: Model is valid
- **GIVEN** a valid JSL model with no errors
- **WHEN** the plugin calls `checkErrors()`
- **THEN** execution proceeds to the transformation phase

### Requirement: Transformation Pipeline Execution

The plugin SHALL execute the `DefaultWorkflow` transformation pipeline with configurable step skipping.

#### Scenario: Full pipeline execution
- **GIVEN** all `ignore*` parameters are `false`
- **WHEN** `defaultWorkflow.startDefaultWorkflow()` is called
- **THEN** the complete transformation chain runs: JSL→PSM→ASM, PSM→Measure, ASM→RDBMS, RDBMS→Liquibase, ASM→Expression

#### Scenario: Skip specific steps
- **GIVEN** `ignorePsm2Asm` is `true`
- **WHEN** the workflow executes
- **THEN** the PSM→ASM transformation step is skipped

#### Scenario: Transformation failure with saveModels enabled
- **GIVEN** `saveModels` is `true` and the workflow throws `IllegalStateException`
- **WHEN** the error is caught
- **THEN** intermediate models are saved to `destination` before `MojoFailureException` is thrown

### Requirement: Database Dialect Detection

The plugin SHALL auto-detect available database dialects from project dependencies.

#### Scenario: HSQLDB dependency present
- **GIVEN** `org.hsqldb:hsqldb` is in the project's artifact dependencies
- **WHEN** `calculateDialects()` runs
- **THEN** "hsqldb" is added to the dialect set

#### Scenario: PostgreSQL dependency present
- **GIVEN** `org.postgresql:postgresql` is in the project's artifact dependencies
- **WHEN** `calculateDialects()` runs
- **THEN** "postgresql" is added to the dialect set

### Requirement: Liquibase Changelog Generation

The plugin SHALL generate a `db.changelog-master.yaml` file referencing the dialect-specific changelog.

#### Scenario: Single dialect
- **GIVEN** only one dialect (e.g., "hsqldb") is detected
- **WHEN** `generateLiquibaseFile()` runs for model "Test"
- **THEN** the file `target/classes/db/changelog/db.changelog-master.yaml` is created referencing `classpath:model/Test-liquibase_hsqldb.changelog.xml`

#### Scenario: Multiple dialects with HSQLDB
- **GIVEN** both "hsqldb" and "postgresql" dialects are detected
- **WHEN** `generateLiquibaseFile()` runs
- **THEN** the changelog references the HSQLDB variant (HSQLDB takes priority)

### Requirement: SDK Code Generation

The plugin SHALL generate Spring SDK source code from the PSM model using Handlebars template cartridges.

#### Scenario: Default template cartridges
- **GIVEN** `sdkTemplateCartridges` uses the default value (common, api, impl, spring)
- **WHEN** `generateSdk()` runs
- **THEN** each cartridge is resolved via `ArtifactResolver.getResolvedTemplateDirectory()` and passed to `PsmGenerator.generateToDirectory()`

#### Scenario: Custom template helpers
- **GIVEN** `sdkTemplateHelpers` contains class names and `scanDependencies` is `true`
- **WHEN** `generateSdk()` runs
- **THEN** both explicitly listed helpers and `@TemplateHelper`-annotated classes discovered via `TemplateHelperFinder` are loaded

#### Scenario: SDK output directory registration
- **WHEN** SDK generation completes successfully
- **THEN** `sdkOutputDirectory` is added to the Maven project's compile source roots via `project.addCompileSourceRoot()`

### Requirement: Template Parameter Configuration

The plugin SHALL merge default, user-specified, and project property template parameters.

#### Scenario: Default parameters
- **WHEN** `generateSdk()` builds the effective template parameters
- **THEN** the map includes `generateOptionalTypes=true`, `generatePayloadValidator=true`, `identifierType=java.io.Serializable`, and prefixed `apiPrefix`, `implPrefix`, `springPrefix` based on `sdkPackagePrefix`

#### Scenario: User-specified parameters override defaults
- **GIVEN** `sdkTemplateParameters` contains `{"generateOptionalTypes": "false"}`
- **WHEN** parameters are merged
- **THEN** user values override the defaults
