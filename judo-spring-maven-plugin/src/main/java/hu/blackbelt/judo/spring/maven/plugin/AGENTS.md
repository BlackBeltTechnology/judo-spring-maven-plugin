# AGENTS.md — `judo-spring-maven-plugin/src/main/java/hu/blackbelt/judo/spring/maven/plugin`

Maven plugin sources: the `transformerWorkflow` goal that parses JSL models, runs the JUDO workflow, saves models and generates SDK code, plus the artifact and classpath helpers it uses.

| File | Purpose |
| --- | --- |
| `ArtifactResolver.java` | Lombok `@Builder` resolver for `mvn:` URLs and `!`-separated archive entries: `getArtifact`, `getArtifactResult`, `getResolvedTemplateDirectory`, `getFileFromArchive`, `extractArchive`. Bugs: the `IOException` catch in `getArtifact` and `getResolvedTemplateDirectory` dereferences a null `fileFromArchive`; `extractArchive` matches entries by `startsWith(path)`. |
| `DialectParam.java` | Bean with `rdbms`, `liquibase` and `asm2rdbmsTrace` strings and their getters and setters. No validation. |
| `ResourceList.java` | `getResources(Log, Set<URL>, Pattern)` lists files in directories and jars. Directory entries match the pattern against the canonical path, jar entries against the entry name. IO errors are rethrown as `Error`. `getResourcesFromDirectory` dereferences `listFiles()` without a null check. |
| `TransformerWorkflowMojo.java` | `@Mojo(name = "transformerWorkflow")` with `@Parameter` fields such as `ignoreAsm2Query`, `destination`, `sdkTemplateCartridges`. `execute` runs the workflow per model. Bugs: `sdkTemplateParameters` is `readonly` and unset by default, so `putAll(null)` throws NPE; a null `destination` breaks `destination.getParentFile()`; `generateLiquibaseFile` writes `file: ""` when no dialect matches. |
