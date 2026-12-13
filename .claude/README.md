# Claude Code harness (mystery backend)

Run `claude` from the repository root. Rules live in `CLAUDE.md` and `.claude/rules/`;
workflows and know-how are skills run by the main session; the only agent is the independent reviewer.
No Python, MCP servers or API keys needed.

## Principles encoded here

- DDD and hexagonal architecture (ports and adapters).
- No Mockito/MockK: a Fake for every driven port; application tests span use case + domain.
  Exception: controller tests mock the command/query handler with `@MockitoBean`.
- Adapters tested with Testcontainers (MongoDB) and WireMock (HTTP).

## Entry points

| Command | Purpose |
| --- | --- |
| `/grill-me <request>` | Interview (`grilling` skill, `model-domain` when behavior is involved) that settles the open design decisions, then writes the plan to `docs/plans/<yyyy-mm-dd>-<slug>.md` |
| `/implement-feature <plan file\|request>` | Test-first in vertical slices (handler, controller, adapter, E2E), then loops through `verify full` and the reviewer agent (at most 2 passes) until clean; stops and asks on decisions outside the plan or after 3 failed fix attempts; reports refactor candidates without applying them |
| `/review [base ref]` | Read-only adversarial review via the `architecture-reviewer` agent |
| `/verify [scope\|full]` | Static rule checks plus unit, integration and E2E tests |
| `/systematic-debugging` | Root cause before any fix; also loads by itself on any failure |

Typical flow: `/grill-me <feature>`, then `/implement-feature docs/plans/<file>.md`, then decide on the reported refactor candidates.

Skills that load automatically when relevant: `model-domain`, `domain-patterns`, `testing-with-fakes`, `test-mothers`,
`adapter-testing`, `controller-testing`, `e2e-testing`, `mongo-persistence`, `web-api`, `outbound-client`, `verify`,
`systematic-debugging`, `grilling`.

Package layout under `infrastructure` is enforced by `/verify`: `rest/<operation>/`, `database/`, `client/`, `config/`.

## Where conventions live

| Kind of instruction | Location |
| --- | --- |
| Applies to every task, one or two lines | `CLAUDE.md` |
| Convention for certain files (loads by path); the single source of truth | `.claude/rules/*.md` (`architecture`, `error-handling`, `testing`, `api-urls`) |
| Procedures, templates and how-to with code | `.claude/skills/*` |
| Independent review in a fresh, read-only context | `.claude/agents/architecture-reviewer.md` |
| Must be enforced mechanically | `/verify` greps, future ArchUnit tests or hooks |

## Why one agent

Work that depends on the conversation (modeling, tests, adapters) runs in the main session through skills, so design
decisions are never lost in a hand-off. The reviewer stays an agent: it must not see the reasoning behind the change,
it must be read-only (its `tools` list enforces that), and `/implement-feature` must be able to spawn it on its own.
Pass it the diff: it cannot see the conversation.

## Sources

- `grilling`: vendored from `mattpocock/skills` (see `skills-lock.json`). `grill-me` started there and is now local.
- Test-first loop and "what a good test is": adapted from the ideas of `mattpocock/skills` `tdd`, not vendored
  (its boundary mocking and per-task seams conflict with the Fakes rule and our fixed seams).
- `systematic-debugging`: from Jesse Vincent's superpowers skills (MIT, `LICENSE` in the skill), with a project section.

## Build setup

Done in `build.gradle.kts` (written but not yet run, see status below):

- Fakes and test mothers live in `src/test/kotlin` (`<context>/<module>/fakes`,
  `<context>/<module>/mother`); there is no `testFixtures` source set.
- `e2eTest` source set and task in `src/e2eTest/kotlin` (same classpath setup as `integrationTest`; whole-application
  happy-path tests; the build is **not yet verified** with this addition; the `TestJwtIssuer` helper it needs does not exist yet).
- `integrationTest` source set and task in `src/integrationTest/kotlin`; inherits the `test` dependencies,
  sees `main` and the compiled `src/test` output (so it reuses the Fakes and test mothers);
  runs after `test` and is part of `check`.
- Mongo image pinned to `mongo:8.0` in `TestcontainersConfiguration` (confirm it matches production).

Still to do:

1. WireMock `wiremock-standalone:3.13.2` is added to the integration test classpath (stable; a 4.0 beta exists).
2. Confirm the build with `./gradlew test integrationTest` (done before OpenAPI was added).
   OpenAPI generation is wired in `build.gradle.kts` (plugin `org.openapi.generator` 7.28.0, generator
   `kotlin-spring`, Spring Boot 4 / Jackson 3, coroutines, interfaces only, plain return types,
   output in `build/generated/openapi`) with a starter `openapi.yaml` that has only `ErrorResponse`.
   Generation is verified to build; the first real operation will show the interface signatures,
   which still need checking against the `web-api` skill templates.
3. API docs UI: `com.scalar.maven:scalar-webflux:0.11.0` (standalone, no springdoc) serves Scalar at
   `/scalar`, pointed at `/openapi.yaml` with `scalar.url`. `SecurityConfiguration` permits the docs
   paths and requires a JWT elsewhere. **Not yet run.** Scalar documents Spring Boot 3.x only; if 0.11.0
   fails on Boot 4, try 0.6.60. The `local` profile holds dummy values (OTLP endpoint, JWK set URI).
3. Spring's test starters may bring Mockito transitively; `/verify` checks imports, so
   the rule is enforced on code, not on the classpath. Optionally exclude it.
4. Added to `build.gradle.kts`, unresolved until the first build: `kotlin-faker:2.0.0-rc.13` (`testImplementation`, object mothers)
   and `jsonassert:2.0-rc1` (`e2eTest` only). Both are release candidates, the latest on Maven Central. Still missing: `mockito-kotlin`
   (controller tests; version to pin).
5. Optional: add ArchUnit tests under `src/test` to enforce the layer rules in CI.

## Permissions

`.claude/settings.json` is shared and conservative: exact read-only Git commands plus
`./gradlew test` and `integrationTest` are pre-approved; secret files are denied. Everything else
asks. Put personal preferences in ignored `.claude/settings.local.json` (add it to `.gitignore`).
This is a development aid, not a security sandbox; review commands before approving.
