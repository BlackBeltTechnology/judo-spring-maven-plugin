## ADDED Requirements

### Requirement: Query Model Stage Parameter

The plugin SHALL expose an `ignoreAsm2Query` parameter (property `ignoreAsm2Query`, default `false`) and pass it to the `DefaultWorkflow` setup parameters, so that the query model is produced and saved with the other models unless it is ignored.

#### Scenario: Parameter unset
- **GIVEN** `ignoreAsm2Query` is not configured and `ignoreAsm2Expression` is `false`
- **WHEN** the mojo executes on a JSL model and saves the models to `destination`
- **THEN** `DefaultWorkflowSetupParameters.ignoreAsm2Query` is `false` and `<name>-query.model` exists next to `<name>-asm.model` and `<name>-expression.model`

#### Scenario: Parameter set to true
- **GIVEN** `ignoreAsm2Query` is `true`
- **WHEN** the mojo executes and saves the models
- **THEN** the ASM2QUERY stage is skipped and no `*-query.model` file exists in `destination`

#### Scenario: Expression stage ignored
- **GIVEN** `ignoreAsm2Expression` is `true` and `ignoreAsm2Query` is `false`
- **WHEN** the workflow executes
- **THEN** the query stage is skipped with a WARN because the run has no expression model, and the build succeeds

## MODIFIED Requirements

### Requirement: Transformation Pipeline Execution

The plugin SHALL execute the `DefaultWorkflow` transformation pipeline with configurable step skipping.

#### Scenario: Full pipeline execution
- **GIVEN** all `ignore*` parameters are `false`
- **WHEN** `defaultWorkflow.startDefaultWorkflow()` is called
- **THEN** the complete transformation chain runs: JSL→PSM→ASM, PSM→Measure, ASM→RDBMS, RDBMS→Liquibase, ASM→Expression, ASM→Query

#### Scenario: Skip specific steps
- **GIVEN** `ignorePsm2Asm` is `true`
- **WHEN** the workflow executes
- **THEN** the PSM→ASM transformation step is skipped

#### Scenario: Transformation failure with saveModels enabled
- **GIVEN** `saveModels` is `true` and the workflow throws `IllegalStateException`
- **WHEN** the error is caught
- **THEN** intermediate models are saved to `destination` before `MojoFailureException` is thrown
