---
paths:
  - "src/test/**"
  - "src/integrationTest/**"
  - "src/e2eTest/**"
---

# Testing rules

## Four kinds of tests

| Kind | Location | Real infrastructure | Purpose |
| --- | --- | --- | --- |
| Application behavior tests | `src/test/kotlin` | none | Whole domain + application boundary through the command/query **handler**, ports replaced by Fakes |
| Controller tests | `src/integrationTest/kotlin` | Spring WebFlux slice, no Docker | Every endpoint through the real web layer and exception handlers: strict happy-path payload and every error response |
| Adapter integration tests | `src/integrationTest/kotlin` | Testcontainers, WireMock | Prove each database and client adapter really works against MongoDB and external HTTP APIs |
| E2E tests | `src/e2eTest/kotlin` | whole app on a random port, Testcontainers, WireMock (JWKS) | Happy-path client journeys through public endpoints only |

## No mocking libraries

- No Mockito, no MockK, no `mock()`, `every {}`, `verify {}`, `@MockBean`/`@MockitoBean`.
- **One exception**: controller tests (`src/integrationTest`, `@WebFluxTest`) declare the **command/query handler** as a
  `@MockitoBean` (and the base class mocks `Clock`). Nothing else is mocked there, and Mockito is never used in
  `src/test` (application tests), adapter integration tests or `src/e2eTest`.
- Every driven port gets a **Fake**: a small in-memory class that behaves like the real thing.
- Assert on **outcomes** (state in the fake, returned values, events captured), not on interactions
  ("was `save` called once").
- Simulate failures with the fake's own hook, e.g. `repository.shouldFailWith(...)` on a
  `FakeRepository`, not with stubbing.

## Fakes

- Live in `src/test/kotlin/.../<context>/<module>/fakes/` (existing: `shared/fakes`), named `Fake<Port>`:
  aggregate repositories are `Fake<Aggregate>Repository` and implement the port **and**
  `FakeRepository<ID, T>` (`shared/fakes/FakeRepository.kt`); others are standalone (`FakeClock`,
  `FakeIdGenerator`, `FakeDomainEventPublisher`, `FakeNotificationSender`). The `<Area>Observability` metric classes are the one
  dependency without a port or a Fake (`.claude/rules/architecture.md`): tests build them over a `SimpleMeterRegistry` through
  `RecordedMetrics` (`shared/observability`). Test mothers live in
  `<context>/<module>/mother` (existing: `shared/mother/ClockMother`). See the `testing-with-fakes` skill.
- Deterministic: no real clock, no random ids, no sleeping. `FakeClock` and `FakeIdGenerator` are
  queue-style: the test declares the values first (`clock.willReturn(...)`, `ids.generateIds(...)` or
  `ids.willReturnRandomIds()`), and an undeclared call fails loudly. Call `resetFake()` to clear.
- **Tests assert through the fake's assertion functions**, not by reaching into its internals.
  Repository fakes inherit them from `FakeRepository`: `assertContains`, `assertContainsId`,
  `assertDoesNotContain`, `assertDoesNotContainId`, `assertEmpty` (note: the `assertContains*` pair
  passes if **any** argument matches, so assert one element per call). Non-repository fakes ship their
  own (`events.assertPublished(UserCreated(id))`, `events.assertNothingPublished()`). They check
  outcomes only (what the fake now holds), never call counts or order of calls. The two exceptions are
  `FakeTransactionRunner`, which counts transactions because "this work ran inside a transaction" has no other
  observable outcome with Fakes (rollback itself is proven against real Mongo, see the transactions bullet below), and
  `FakeInvestigationEventRepository.searchesSoFar()`, which counts searches because "one poll loop serves many
  subscribers" has no other observable outcome (tests compare the count over a time window, never an absolute number).
  Keep each Fake faithful to the real adapter (same ordering, same "not found" result, same overwrite semantics).

## Object mothers (`src/test/kotlin/.../<context>/<module>/mother`)

- **Every value object and every aggregate has an object mother** (`EmailMother`, `UserIdMother`, `UserMother`), the
  only way tests create domain objects. Entities inside an aggregate get one too. See the `test-mothers` skill.
- Random data comes from **Kotlin Faker** (`io.github.serpro69:kotlin-faker`), through one shared `TestFaker`.
  `random()` returns a valid instance; `of(raw)` builds a specific one; aggregates take every field as a parameter with a
  random default, and have named factories per sealed state (`UserMother.confirmed()`).
- Mothers build through the real domain factories (`createOrElse`, `create`/`restore`), so an invalid mother fails loudly.
- A test never depends on a specific random value: anything it asserts on, it passes in explicitly or reads from the object it created.

## Application behavior tests

- One test class per use-case behavior area (`CreateUserTest`) driving the **command/query handler** (its public API),
  which exercises **everything below it**: raw-to-value-object parsing, the use case, aggregates, value objects, events,
  domain services. Do not unit-test those in
  isolation for ordinary behavior; cover them through the use case.
- **Class structure (required):** each test class declares one private fake per port, builds the service
  under test (the handler) directly from those fakes (real code everywhere below it), and has a `@BeforeEach setUp()`
  that calls `resetFake()` on every fake, then the tests. No shared `TestApp`, base class or fixture.
  See the example in the `testing-with-fakes` skill. No Spring context, no Docker, runs in milliseconds.
- Pure domain unit tests are allowed only for intricate invariants or value-object parsing that is
  clumsy to reach through a use case.
- Cover: happy path, each business-rule rejection (assert the domain exception type), idempotency,
  emitted domain events, and persistence outcome via the fake.
- Use test mothers from `<context>/<module>/mother` (`UserMother`, `EmailMother`, `ClockMother`), not repeated constructors.
- Coroutines: use `runTest` from `kotlinx-coroutines-test`.
- Naming: `` `method_when<conditions>_should<result>` `` or plain-language backtick names that state
  the behavior. Be consistent within a context.

## Adapter integration tests (`src/integrationTest/kotlin`)

- **Persistence**: exercise the adapter through its port (`save`, then `find`/`search`/`exists`/`delete` for every criteria
  variant) against a real MongoDB with Testcontainers (`MongoDBContainer`, pinned image tag, never `latest` in committed tests).
  Share one container per test run.
  - The test depends on the **port** only. The Spring Data repository (`Jpa<Aggregate>Repository`) is allowed only in
    special cases: saving a corrupt or legacy document the adapter could never write, and reading the stored document
    back to assert its shape or to read what the port has no `find` for. **Never `ReactiveMongoTemplate`**
    (or any other Mongo API) in a repository test.
  - **Assertions go through the port first.** Before asserting on the Spring Data repository, ask whether a port function
    (`find`, `search`, `exists`) can observe the same fact, and use it if so. A fact is provable through the port when its
    effect is visible there: a replaced state (`find` returns the new version), a freed unique key (a new save succeeds and
    `find` returns it), a saved aggregate being present (`exists`, `find`). Only what no port function can observe
    (stored field shape, a null or absent stored field, an inactive aggregate when the port has no `find` for it) may be
    asserted on the Spring Data repository, and only through one small named helper (for example `stored(...)`).
    Never add a port method just to make a test easier; if the fact matters to a use case, raise it instead.
  - Indexes are asserted by behavior through the port (a duplicate save throws the driver's exception, a sparse key does
    not block), never by inspecting index metadata. Spring Data builds indexes **asynchronously** and only logs a failure,
    so every repository test imports the shared test support `MongoIndexesConfiguration` (`src/test`), which builds all
    indexes before any test runs. **Never probe for an index by saving conflicting data** (for example two documents with
    the same unique value): if the index does not exist yet both saves succeed and the later index build fails on that
    duplicate, so the index never exists and every test fails.
  - No cleanup of collections: each test uses its own unique mother data.
  - **Transactions** are proven against real Mongo (the Testcontainers `MongoDBContainer().withReplicaSet()`; a standalone container fails with "Transaction numbers are only allowed on a replica set member") with the real `TransactionRunner`:
    commit, rollback of every write (including counters), nested joining, bounded retry on a transient error, no retry
    on anything else. Application tests use `FakeTransactionRunner` (shared/fakes), which runs the block and counts
    transactions; it does not simulate rollback, so never assert rollback with Fakes. Its `failOnCommitWith(error)` throws
    after the outermost block returns (nested calls join, as with the real runner), to prove that work meant to happen only
    after a commit (recording a metric) does not happen when the commit fails.
- **Outbound HTTP clients**: WireMock stubs the remote service. Cover success, 4xx, 5xx, timeout,
  malformed body, and request shape (path, headers, auth, body).
- **Wiring smoke test**: one `@SpringBootTest` that boots the full context with Testcontainers to
  catch bean wiring and configuration errors.
- Never mock the thing the adapter exists to talk to.

## Controller tests (`src/integrationTest/kotlin`, no Docker)

Errors are produced by `@RestControllerAdvice` handlers, which only run through the web layer, so every
controller is tested with a WebFlux slice (`@WebFluxTest` + `WebTestClient`), never by calling the method. See
the `controller-testing` skill for the template.

- Real controller, real security configuration, real `<Model>ExceptionHandler` and `GlobalExceptionHandler`; the
  command/query handler is a `@MockitoBean` (the only allowed mock); shared setup lives in one minimal `AbstractControllerTest`,
  with no per-class `@TestConfiguration`.
- **Happy path** (one per operation): assert status, relevant headers and the **entire response body** with a
  strict JSON comparison, so any added, removed or renamed field fails. The request and the expected response are
  **literal JSON** in the test, never built from the generated DTOs. The stubbed command also proves the request was mapped correctly. Time is fixed by the base class's `Clock`.
- **Every error condition**, each asserting status and the full error body: every subclass of the model's sealed
  exception the operation can raise, every request validation rule, malformed body, `401`, `403` where it
  applies, and the unexpected-failure `500` (which must not leak the internal message).
- A coverage guard per model fails when a sealed subclass has no controller scenario.

## E2E tests (`src/e2eTest/kotlin`, Docker)

The real application on a random port, called over HTTP like a client. See the `e2e-testing` skill.

- **Happy paths only**: error conditions belong to the controller tests.
- One test per **client journey** (a sequence real clients perform), using only endpoints clients are meant
  to call. Arrange, act and assert **only through the public API**: never touch beans, repositories or the database.
- Everything is real (clock, ids, security with a real signed JWT, MongoDB via Testcontainers). Values the
  system generates are asserted by shape and reused to chain calls, not compared with fixed values.
- Each test creates its own unique data and does not depend on order or on an empty database.
- Every journey extends one minimal `AbstractE2ETest` (server, authenticated client only).
- Request bodies and expected responses are **JSON files** in `src/e2eTest/resources/<context>/{requests,responses}`,
  loaded with `FileLoaderForTest` (placeholders `{{name}}` replaced from pairs), never inline strings. Generated
  values are not in the file. Each test asserts payloads itself with JSONAssert.

## What a good test is

- **Behavior through a fixed seam.** Tests sit only at the four seams above: the command/query handler, the WebFlux
  slice, an adapter through its port, the public API in E2E. A test reads like a specification of what the system does
  (`an accusation after the investigation ended is rejected`), not of how.
- **No tautologies.** The expected value comes from an independent source (a literal, a worked example, the spec),
  never recomputed with the logic under test.
- **No side channels.** Assert what the seam exposes: the handler's result, the fake's assertion functions, the HTTP
  response, the port. Never reach past it (private functions, internal collaborators, the database behind a port).
- **Written first.** New behavior starts with a failing test at its seam, one test and one minimal change at a time
  (`/implement-feature`).

## Quality bar

- Tests fail for the right reason: break the behavior and see red before trusting a green.
- No `Thread.sleep`; use `runTest` virtual time or awaiting helpers.
- Tests are independent and order-agnostic; no shared mutable state between tests.
