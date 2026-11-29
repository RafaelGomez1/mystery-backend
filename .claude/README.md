# Claude Code harness (mystery backend)

Run `claude` from the repository root. Rules live in `CLAUDE.md` and `.claude/rules/`;
workflows are skills; specialist roles are agents. No Python, MCP servers or API keys needed.

## Principles encoded here

- DDD and hexagonal architecture (ports and adapters).
- No Mockito/MockK: a Fake for every driven port; application tests span use case + domain.
- Adapters tested with Testcontainers (MongoDB) and WireMock (HTTP); contract tests keep Fakes honest.

## Entry points

| Command | Purpose |
| --- | --- |
| `/plan-feature <request>` | Read-only plan: paths, ports, tests, acceptance criteria |
| `/model-domain <feature>` | Read-only DDD model via the `domain-modeler` agent |
| `/implement-feature <request>` | Domain, application, fakes/tests, adapters, review, verify |
| `/review [base ref]` | Read-only adversarial review via `architecture-reviewer` |
| `/verify [scope\|full]` | Static rule checks plus unit and integration tests |

Focused skills load automatically when relevant: `testing-with-fakes`, `adapter-testing`,
`mongo-persistence`, `web-api`, `outbound-client`.

## Agents

| Agent | Writes code? | Role |
| --- | --- | --- |
| `domain-modeler` | no | Aggregates, value objects, invariants, events, use cases, ports |
| `architecture-reviewer` | no | Tries to break the change against architecture and testing rules |
| `test-engineer` | tests only | Fakes, test mothers, contract tests, application behavior tests |
| `adapter-engineer` | `infrastructure/**`, `src/integrationTest/**` | Web, Mongo and HTTP adapters, wiring, integration tests |

Domain and application code is written by the main session so design decisions stay in one
place. Subagents do not see the conversation: always pass them the files or diff.

## Build setup

Done in `build.gradle.kts` (written but not yet run, see status below):

- `java-test-fixtures` plugin: Fakes, test mothers and contract tests in `src/testFixtures/kotlin`.
- `integrationTest` source set and task in `src/integrationTest/kotlin`; inherits the `test` classpath,
  sees `main` and `testFixtures`; runs after `test` and is part of `check`.
- Mongo image pinned to `mongo:8.0` in `TestcontainersConfiguration` (confirm it matches production).

Still to do:

1. WireMock `wiremock-standalone:3.13.2` is added to the integration test classpath (stable; a 4.0 beta exists).
2. Confirm the build with `./gradlew test integrationTest`.
3. Spring's test starters may bring Mockito transitively; `/verify` checks imports, so
   the rule is enforced on code, not on the classpath. Optionally exclude it.
4. Optional: add ArchUnit tests under `src/test` to enforce the layer rules in CI.

## Permissions

`.claude/settings.json` is shared and conservative: exact read-only Git commands plus
`./gradlew test` and `integrationTest` are pre-approved; secret files are denied. Everything else
asks. Put personal preferences in ignored `.claude/settings.local.json` (add it to `.gitignore`).
This is a development aid, not a security sandbox; review commands before approving.
