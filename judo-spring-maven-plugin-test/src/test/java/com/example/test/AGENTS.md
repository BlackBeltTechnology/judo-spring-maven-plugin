# AGENTS.md — `judo-spring-maven-plugin-test/src/test/java/com/example/test`

JUnit 5 tests of the integration module: the generated model files of the two `transformerWorkflow` executions, and a Spring Boot DAO round trip.

| File | Purpose |
| --- | --- |
| `IgnoreAsm2QueryTest.java` | Checks the `transformerWorkflow` goal, which runs twice in the build. Default run: `Test-query.model` exists under `target/generated-sources/model`. `ignoreAsm2Query=true` run: no `*-query.model` under `target/ignore-asm2query/model`. Reads `basedir` and depends on the Maven build having run first. |
| `TestApplicationTest.java` | `@SpringBootTest` with `useMainMethod = ALWAYS`. Autowires `PersonDao`, creates a person and asserts first name, last name and derived `getFullName`. Creates data without cleanup. |
