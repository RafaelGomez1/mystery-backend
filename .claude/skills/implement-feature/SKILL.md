---
name: implement-feature
description: End-to-end implementation of a backend feature (domain, application, fakes, tests, adapters, review, verify). Invoke explicitly with /implement-feature.
argument-hint: <feature request>
disable-model-invocation: true
---

Implement: $ARGUMENTS

State the plan in a line or two first (what changes, what could break, how you will confirm).
Make the smallest change that satisfies the request. Follow the order below; do not skip steps.

1. **Model**: if domain behavior is involved, get the `domain-modeler` model (or `/model-domain`). Resolve open questions with the user.
2. **Domain and application (do this yourself)**: value objects, aggregate behavior, domain events, sealed exceptions, and per use case an `application/<use-case>/` package with the command/query, its handler (takes the ports, builds the use case as a `private val`, parses raw input into value objects) and the use case, plus driven port interfaces. Pure Kotlin, no framework imports. See `.claude/rules/architecture.md`.
3. **Tests first-class, no mocks**: delegate to `test-engineer` for Fakes, object mothers (every new value object and aggregate) and application behavior tests that drive the handler and span use case and domain. Pass it the list of changed files. See `.claude/rules/testing.md`.
4. **Adapters**: delegate to `adapter-engineer` for controllers, Mongo/HTTP adapters, wiring in `<Module>Dependencies` (only adapters and handlers are beans), and their tests: controller tests (WebFlux slice: strict happy-path payload and every error condition), Testcontainers/WireMock adapter tests, and an E2E happy-path journey for each new client-facing endpoint. Pass it the ports and use cases created.
5. **Review**: delegate to `architecture-reviewer` with the full diff. Fix blockers and majors, then re-run it if you changed anything significant.
6. **Verify**: run `/verify` (the `verify` skill). Do not report done until you have read passing output.

Final report: what changed (paths), what ran and the result, what you could not run (for example
Docker unavailable or the `integrationTest`/`e2eTest` tasks not yet configured), and any follow-ups.
A person reviews and merges; never push or merge.
