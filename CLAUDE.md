# Mystery backend

Kotlin / Spring Boot backend for the mystery game. Stack (see `build.gradle.kts`):
Kotlin 2.4, Java 25 toolchain, Spring Boot 4.2, WebFlux + coroutines, reactive MongoDB,
OAuth2 resource server, Micrometer (New Relic), Jackson 3 (`tools.jackson`), Testcontainers.

Base package: `mystery.game.backend`.

## Non-negotiable principles

1. **DDD.** Model the business in the domain layer: aggregates, entities, value objects,
   domain events, domain services, domain exceptions. Use the ubiquitous language of the
   mystery game in code, tests and docs.
2. **Hexagonal architecture (ports and adapters).** The domain and application layers know
   nothing about Spring, Mongo, HTTP, Jackson or any other framework. Adapters depend inward,
   never the reverse.
3. **No mocking libraries.** No Mockito, no MockK. Every driven port has a hand-written
   **Fake** (in-memory, deterministic). See `.claude/rules/testing.md`.
4. **Application tests are behavior tests that span the boundary.** A "create user" test
   drives the use case through its public API with fakes for the ports and asserts on
   outcomes. It exercises the use case, aggregates, value objects, domain events and domain
   services together, not one class in isolation.
5. **Adapters are tested against real things.** Persistence adapters with Testcontainers,
   outbound HTTP clients with WireMock. Fakes are kept honest by running the same contract
   test against the fake and the real adapter.

## Package layout (feature-first)

```
mystery.game.backend.<context>/
  domain/          pure Kotlin: aggregates, value objects, events, exceptions, domain services
  application/     use cases + driven ports (interfaces); pure Kotlin
    port/          driven (outbound) ports: repositories, gateways, publishers, Clock, IdGenerator
  infrastructure/
    web/           driving adapters: WebFlux controllers/handlers, request/response DTOs, mappers
    persistence/   Mongo documents, repository adapters, mappers
    client/        outbound HTTP adapters (WebClient)
    config/        Spring @Configuration that wires use cases and adapters
mystery.game.backend.shared/   cross-cutting: shared kernel types, error handling, observability, security config
```

Details and examples are in `.claude/rules/architecture.md`.

## Source sets and commands

| Source set | Contents | Command |
| --- | --- | --- |
| `src/main/kotlin` | production code | `./gradlew build` |
| `src/test/kotlin` | domain + application behavior tests (fakes only, no Docker) | `./gradlew test` |
| `src/testFixtures/kotlin` | Fakes, test mothers (builders), repository/gateway **contract tests** | n/a |
| `src/integrationTest/kotlin` | adapter tests: Testcontainers, WireMock, WebFlux slices | `./gradlew integrationTest` |

`testFixtures` and `integrationTest` are **not configured in `build.gradle.kts` yet**. Set them
up before relying on them (see `.claude/README.md`, "Build prerequisites"). Integration tests
need Docker.

## Workflow

- `/plan-feature <request>`: read-only plan.
- `/model-domain <feature>`: read-only DDD model.
- `/implement-feature <request>`: domain, application, fakes, tests, adapters, review, verify.
- `/review [base ref]`: read-only adversarial review.
- `/verify [scope|full]`: run the checks and report honestly.

Plan, then implement the smallest change, then run the checks and read the output before
saying anything is done. A person reviews and merges.

## Hard rules

- Never read, print or commit secrets (`.env*`, keys, tokens, connection strings).
- Domain and application code must not import `org.springframework.*`, `org.springframework.data.*`,
  `tools.jackson.*`, `org.mongodb.*` or `org.bson.*`.
- Do not add `org.mockito` or `io.mockk` dependencies or imports.
- Keep client-facing error messages short and stable. Technical detail goes to logs, never to the response.
- Use `suspend` functions and `Flow` for async code. Never block (`runBlocking`, `.block()`) in main code.
- Web is a driving adapter only: controllers contain no business rules and no `try/catch`.
