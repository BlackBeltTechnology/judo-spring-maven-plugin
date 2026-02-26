# Integration Test Specification

## Purpose

The `judo-spring-maven-plugin-test` module verifies the plugin's end-to-end functionality by running it against a sample JSL model (`Test.jsl`) in a Spring Boot application and asserting that the expected SDK files are generated with correct content.

## Architecture

The test module is a Spring Boot application (`TestApplication`) that imports the generated `TestDaoModules` class. The build process exercises the plugin during `generate-sources` phase, then maven-verifier-plugin validates the generated output in the `test` phase. The sample model defines a single `Person` entity with fields `firstName`, `lastName`, and a computed `fullName`.

Key files:
- `src/main/resources/model/Test.jsl` — Sample JSL model
- `src/main/java/com/example/test/TestApplication.java` — Spring Boot app importing generated `TestDaoModules`
- `src/test/java/com/example/test/TestApplicationTest.java` — Spring Boot test class

## Requirements

### Requirement: Plugin Execution in Generate-Sources Phase

The plugin SHALL execute during the `generate-sources` lifecycle phase and produce SDK output from the Test.jsl model.

#### Scenario: Successful model transformation
- **GIVEN** `Test.jsl` defines `model Test` with entity `Person` having fields `firstName`, `lastName`, and computed `fullName`
- **WHEN** Maven runs `generate-sources` phase
- **THEN** the plugin transforms the JSL model through the full pipeline and generates SDK files under `target/generated-sources/model/sdk/Test/`

### Requirement: Generated DAO Modules Class

The plugin SHALL generate a `TestDaoModules.java` Spring configuration class that can be imported by the application.

#### Scenario: TestDaoModules exists
- **WHEN** the plugin completes generation for model "Test"
- **THEN** the file `target/generated-sources/model/sdk/Test/hu/blackbelt/judo/spring/TestDaoModules.java` exists

#### Scenario: TestDaoModules contains PersonDao
- **WHEN** the generated `TestDaoModules.java` is inspected
- **THEN** it contains a reference to `hu.blackbelt.judo.api.test.test.person.PersonDao`

### Requirement: Spring Boot Application Integration

The generated SDK code SHALL be compatible with Spring Boot auto-configuration.

#### Scenario: Application boots with generated modules
- **GIVEN** `TestApplication` is annotated with `@Import(TestDaoModules.class)`
- **WHEN** the Spring Boot application context starts
- **THEN** the application reaches the "ready" state and logs "Application ready"

### Requirement: Computed Field Generation

The plugin SHALL correctly transform JSL computed fields into SDK code.

#### Scenario: Computed fullName field
- **GIVEN** `Test.jsl` defines `field String fullName <= self.firstName + " " + self.lastName`
- **WHEN** the model is transformed
- **THEN** the generated SDK includes the `fullName` field as a derived/computed attribute in the Person entity representation
