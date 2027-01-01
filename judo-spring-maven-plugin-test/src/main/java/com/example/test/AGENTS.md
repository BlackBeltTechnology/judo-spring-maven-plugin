# AGENTS.md — `judo-spring-maven-plugin-test/src/main/java/com/example/test`

Spring Boot application used as the plugin's integration target.

| File | Purpose |
| --- | --- |
| `TestApplication.java` | `@SpringBootApplication` entry point that imports `TestDaoModules`. `main` calls `SpringApplication.run`; `ready()` logs `Application ready` on `ApplicationReadyEvent`. |
