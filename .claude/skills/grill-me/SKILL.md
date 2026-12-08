---
name: grill-me
description: Read-only interview that settles the design of a backend feature, then produces the plan. Invoke explicitly with /grill-me.
argument-hint: <feature request>
disable-model-invocation: true
---

Grill and plan: $ARGUMENTS

Read-only. Do not edit files or run builds.

1. Read `CLAUDE.md`, `.claude/rules/architecture.md`, `.claude/rules/testing.md` and the code of the affected context.
2. If the request touches domain behavior, delegate to the `domain-modeler` agent and include its model.
3. Call the Skill tool with "grilling" on the request and the open questions of the model. Look up facts in the
   code yourself; ask the user only for decisions.
4. Once the user confirms a shared understanding, produce:
   - **Goal** in one or two lines, and what is explicitly out of scope.
   - **Layers touched**: domain, application, ports, adapters, config. List exact paths, new and changed.
   - **New or changed ports** and their Fakes.
   - **Tests**: application behavior tests (cases listed), controller tests (the happy-path payload and every
     error condition per operation), adapter integration tests (Testcontainers/WireMock), and the E2E happy-path
     journey for each new client-facing endpoint.
   - **Risks**: what could break, migrations or index changes, security impact, API compatibility.
   - **Acceptance criteria** as checkable statements, and the commands that prove them.
   - **Open questions** that remain after grilling and still change the plan.
