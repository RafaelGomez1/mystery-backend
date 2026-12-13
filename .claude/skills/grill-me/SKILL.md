---
name: grill-me
description: Interview that settles the design of a backend feature, then writes the plan to docs/plans. Invoke explicitly with /grill-me.
argument-hint: <feature request>
disable-model-invocation: true
---

Grill and plan: $ARGUMENTS

Read-only except for the plan file written in step 5. Do not edit code or run builds.

1. Read `CLAUDE.md`, `.claude/rules/architecture.md`, `.claude/rules/testing.md` and the code of the affected context.
2. If the request touches domain behavior, run the `model-domain` skill and include its model.
3. Call the Skill tool with "grilling" on the request and the open questions of the model. Look up facts in the
   code yourself; ask the user only for decisions.
4. Once the user confirms a shared understanding, produce:
   - **Goal** in one or two lines, and what is explicitly out of scope.
   - **Layers touched**: domain, application, ports, adapters, config. List exact paths, new and changed.
   - **New or changed ports** and their Fakes.
   - **Tests**, in the order `/implement-feature` will write them: application behavior tests (cases listed),
     controller tests (the happy-path payload and every error condition per operation), adapter integration tests
     (Testcontainers/WireMock), and the E2E happy-path journey for each new client-facing endpoint.
   - **Risks**: what could break, migrations or index changes, security impact, API compatibility.
   - **Acceptance criteria** as checkable statements (`- [ ]`), and the commands that prove them.
   - **Open questions** that remain after grilling and still change the plan.
5. Write the plan to `docs/plans/<yyyy-mm-dd>-<kebab-slug>.md` and give the user the path, to pass to
   `/implement-feature <path>`.
