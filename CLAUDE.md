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
3. **No mocking libraries, with one exception.** No Mockito, no MockK. Every driven port has a hand-written
   **Fake** (in-memory, deterministic). The only exception: controller tests (`src/integrationTest`) declare the
   use case as a `@MockitoBean`. See `.claude/rules/testing.md`.
4. **Application tests are behavior tests that span the boundary.** A "create user" test
   drives the use case through its public API with fakes for the ports and asserts on
   outcomes. It exercises the use case, aggregates, value objects, domain events and domain
   services together, not one class in isolation.
5. **Adapters are tested against real things.** Persistence adapters with Testcontainers,
   outbound HTTP clients with WireMock. Controllers are tested through a WebFlux slice (strict happy-path
   payload, every error response); E2E tests cover happy-path client journeys only.

## Package layout (feature-first)

```
mystery.game.backend.<context>/
  domain/          pure Kotlin: aggregates, value objects, events, exceptions, domain services
  application/     use cases + driven ports (interfaces); pure Kotlin
    port/          driven (outbound) ports: repositories, gateways, publishers, Clock, IdGenerator
  infrastructure/
    web/           driving adapters: controllers implementing generated OpenAPI interfaces, mappers, exception handlers
    persistence/   Spring Data MongoDB: Jpa* documents + conversion extension functions, CoroutineCrudRepository interfaces, port adapters
    client/        outbound HTTP adapters (WebClient)
    config/        Spring @Configuration that wires use cases and adapters
mystery.game.backend.shared/   cross-cutting: shared kernel types, error handling, observability, security config
```

Details are in `.claude/rules/architecture.md` (layers, ports), `.claude/rules/error-handling.md`
(exceptions and HTTP mapping) and `.claude/rules/testing.md`; code templates are in the
`domain-patterns`, `web-api` and `testing-with-fakes` skills.

## Source sets and commands

| Source set | Contents | Command |
| --- | --- | --- |
| `src/main/kotlin` | production code | `./gradlew build` |
| `src/test/kotlin` | domain + application behavior tests (fakes only, no Docker), plus the shared test support: Fakes (`<context>/fakes`), test mothers (`<context>/mother`) | `./gradlew test` |
| `src/integrationTest/kotlin` | controller tests (WebFlux slice, strict payloads, every error) and adapter tests (Testcontainers, WireMock) | `./gradlew integrationTest` |
| `src/e2eTest/kotlin` | end-to-end tests: the whole app on a random port, called over HTTP, happy-path client journeys only | `./gradlew e2eTest` |
| `src/main/resources/static/openapi.yaml` | API contract; generates interfaces and DTOs into `build/generated/openapi`; rendered by Scalar at `/scalar` | `./gradlew openApiGenerate` (also runs before `compileKotlin`) |

`integrationTest` and `e2eTest` see `main` and the compiled `src/test` output, so they reuse the Fakes
and mothers. Adapter integration tests and E2E tests need Docker; controller tests do not. Existing baseline: `FakeClock`,
`FakeIdGenerator` (`shared/fakes`) and `ClockMother` (`shared/mother`).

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
- Profiles hold **dummy** values only, never real secrets: `application-local.properties` (profile `local`,
  must be activated explicitly when running locally: `spring.profiles.active=local`) and
  `src/test/resources/application-test.properties` (profile `test`, set automatically for all Gradle
  test tasks). Real environments set `spring.profiles.active` and provide secrets externally.
- Domain and application code must not import `org.springframework.*`, `org.springframework.data.*`,
  `tools.jackson.*`, `org.mongodb.*` or `org.bson.*`.
- No `io.mockk` anywhere. `org.mockito` / `@MockitoBean` only in controller tests under `src/integrationTest`,
  and only to mock use cases (and the `Clock` in the controller-test base class); never in `src/test` or `src/e2eTest`.
- Business failures are thrown only as a subclass of the model's sealed `<Model>Exception`.
  Controllers handle no errors: one `<Model>ExceptionHandler` per sealed exception maps it to the
  generated error response, and one `GlobalExceptionHandler` covers everything else
  (`.claude/rules/error-handling.md`). Client messages are short and stable; technical detail goes to logs.
- Use `suspend` functions and `Flow` for async code. Never block (`runBlocking`, `.block()`) in main code.
  Never use stdlib `runCatching` or `catch (Throwable/Exception)` in suspend code: it swallows cancellation.
- Value objects have private constructors and a `createOrElse(raw) { error }` factory; variants with
  different data are sealed types (`.claude/skills/domain-patterns`).
- OpenAPI-first: `src/main/resources/static/openapi.yaml` defines endpoints, requests, responses and
  error codes. Update it before the code; never hand-write API DTOs or endpoint interfaces.
- Web is a driving adapter only: controllers implement generated interfaces and contain no business rules.
