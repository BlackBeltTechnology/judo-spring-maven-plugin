# Tasks

Module-level tasks of the master change `openspec/changes/persisted-query-model` (judo-ng superproject), fold for
`judo-spring-maven-plugin` (rank 10).

## 1. TransformerWorkflowMojo parameter

- [ ] 1.1 `TransformerWorkflowMojo` maps a new `ignoreAsm2Query` parameter (default `false`). Update the
      `transformer-workflow` spec delta and the `AGENTS.md` row. Verify: a mojo test (or the plugin's integration
      test) shows the query file; `openspec validate` in the store.

## 2. Folded tests

- [ ] 2.1 Add unit test: spring plugin ignoreAsm2Query param — copy harness glue from spring/judo-spring-maven-plugin/judo-spring-maven-plugin-test/src/test/java/com/example/test/TestApplicationTest.java (the mojo module has no tests, see test-plan "New infra"); Triple: `TransformerWorkflowMojo` with `ignoreAsm2Query` unset / `true` / mojo execute on the plugin's test model / unset → the query file; `true` → none (test-plan #TP-7)
