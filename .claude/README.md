# Claude Code harness (mystery backend)

Run `claude` from the repository root. Rules live in `CLAUDE.md` and `.claude/rules/`;
workflows are skills; specialist roles are agents. No Python, MCP servers or API keys needed.

## Principles encoded here

- DDD and hexagonal architecture (ports and adapters).
- No Mockito/MockK: a Fake for every driven port; application tests span use case + domain.
  Exception: controller tests mock the command/query handler with `@MockitoBean`.
- Adapters tested with Testcontainers (MongoDB) and WireMock (HTTP).

## Entry points

| Command | Purpose |
| --- | --- |
| `/plan-feature <request>` | Read-only plan: paths, ports, tests, acceptance criteria |
| `/grill-me <request>` | Read-only plan after an interview (`grilling` skill) that settles the open design decisions |
| `/model-domain <feature>` | Read-only DDD model via the `domain-modeler` agent |
| `/implement-feature <request>` | Domain, application, fakes/tests, adapters, review, verify |
| `/review [base ref]` | Read-only adversarial review via `architecture-reviewer` |
| `/verify [scope\|full]` | Static rule checks plus unit and integration tests |

Focused skills load automatically when relevant: `domain-patterns`, `testing-with-fakes`,
`adapter-testing`, `controller-testing`, `e2e-testing`, `test-mothers`, `mongo-persistence`, `web-api`, `outbound-client`.

Package layout under `infrastructure` is enforced by `/verify`: `rest/<operation>/`, `database/`, `client/`, `config/`.

## Where conventions live

| Kind of instruction | Location |
| --- | --- |
| Applies to every task, one or two lines | `CLAUDE.md` |
| Convention for certain files (loads by path) | `.claude/rules/*.md` (`architecture`, `error-handling`, `testing`) |
| Templates and how-to with code | `.claude/skills/*` |
| Checklist for a specialist | `.claude/agents/*` |
| Must be enforced mechanically | `/verify` greps, future ArchUnit tests or hooks |

## Agents

| Agent | Writes code? | Role |
| --- | --- | --- |
| `domain-modeler` | no | Aggregates, value objects, invariants, events, use cases, ports |
| `architecture-reviewer` | no | Tries to break the change against architecture and testing rules |
| `test-engineer` | tests only | Fakes, test mothers, application behavior tests |
| `adapter-engineer` | `infrastructure/**`, `src/integrationTest/**`, `src/e2eTest/**` | Web, Mongo and HTTP adapters, wiring, controller, adapter and E2E tests |

Domain and application code is written by the main session so design decisions stay in one
place. Subagents do not see the conversation: always pass them the files or diff.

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
   fails on Boot 4, try 0.6.60. The `local` profile holds dummy values (New Relic, JWK set URI).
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
