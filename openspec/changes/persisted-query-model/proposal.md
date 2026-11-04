## Why

The `persisted-query-model` feature makes every model build path write a `<name>-query.model` artifact next to the
ASM and expression models, so the runtime boots from it instead of rebuilding the query model. The Spring Maven
plugin runs the `JslDefaultWorkflow` through `TransformerWorkflowMojo` and is one of those build paths; it must
expose the stage switch. The master change is `openspec/changes/persisted-query-model` in the judo-ng superproject
(decisions D1-D10, D6 for the build paths).

## What Changes

- `TransformerWorkflowMojo` gets a new `ignoreAsm2Query` `@Parameter` (property `ignoreAsm2Query`, default
  `false`) and maps it into `DefaultWorkflowSetupParameters` next to `ignoreAsm2Expression`.
- With the default, the workflow's ASM2QUERY stage runs after the ASM block and `DefaultWorkflowSave.saveModels`
  writes `<name>-query.model` into `destination` (`target/generated-sources/model`) together with the other models;
  `model/**` is already registered as a resource, so the file is packaged without further change.
- The stage needs the run's expression model: with `ignoreAsm2Expression=true` the workflow skips the stage with a
  WARN (behaviour owned by `judo-tatami-jsl`).
- Not BREAKING: the new parameter defaults to the new behaviour, and `ignoreAsm2Query=true` restores the old output
  (rollback).

## Capabilities

### New Capabilities
<!-- None. -->

### Modified Capabilities
- `transformer-workflow`: `TransformerWorkflowMojo` maps the `ignoreAsm2Query` parameter; the pipeline chain gains
  ASM→Query.

## Impact

- Files: `judo-spring-maven-plugin/src/main/java/hu/blackbelt/judo/spring/maven/plugin/TransformerWorkflowMojo.java`
  (parameter + builder call), the plugin `AGENTS.md` row and the parameter listing in
  `docs/pages/judo-spring-maven-plugin.adoc`; a new unit test (test-plan #TP-7).
- Dependencies: `judo-tatami-jsl-workflow` (`DefaultWorkflowSetupParameters.ignoreAsm2Query`, from the
  `judo-tatami-jsl` change of this feature) and, transitively, `judo-tatami-asm2query`. No new direct dependency.
- Rank: 10 in `project-meta.yml`; builds after `judo-tatami-jsl` and `judo-tatami-base`.
- Rollback: set `ignoreAsm2Query=true` in the plugin configuration (or `-DignoreAsm2Query=true`), or revert the
  parameter; consumers fall back to building the query model at boot.
