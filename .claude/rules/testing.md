---
paths:
  - "src/test/**"
  - "src/integrationTest/**"
---

# Testing rules

## Three kinds of tests

| Kind | Location | Real infrastructure | Purpose |
| --- | --- | --- | --- |
| Application behavior tests | `src/test/kotlin` | none | Whole domain + application boundary through the use case public API, ports replaced by Fakes |
| Contract tests | `src/test/kotlin` (abstract, next to the Fake; `integrationTest` reuses them) | none (fake) / real (adapter) | One behavior spec per port, run against the Fake and against the real adapter |
| Adapter integration tests | `src/integrationTest/kotlin` | Testcontainers, WireMock | Prove each adapter really works against MongoDB, external HTTP APIs, and the web stack |

## No mocking libraries

- No Mockito, no MockK, no `mock()`, `every {}`, `verify {}`, `@MockBean`/`@MockitoBean`.
- Every driven port gets a **Fake**: a small in-memory class that behaves like the real thing.
- Assert on **outcomes** (state in the fake, returned values, events captured), not on interactions
  ("was `save` called once").
- Simulate failures with the fake's own hook, e.g. `repository.shouldFailWith(...)` on a
  `FakeRepository`, not with stubbing.

## Fakes

- Live in `src/test/kotlin/.../<context>/fakes/` (existing: `shared/fakes`), named `Fake<Port>`:
  aggregate repositories are `Fake<Aggregate>Repository` and implement the port **and**
  `FakeRepository<ID, T>` (`shared/fakes/FakeRepository.kt`); others are standalone (`FakeClock`,
  `FakeIdGenerator`, `FakeDomainEventPublisher`, `FakeNotificationSender`). Test mothers live in
  `<context>/mother` (existing: `shared/mother/ClockMother`). See the `testing-with-fakes` skill.
- Deterministic: no real clock, no random ids, no sleeping. `FakeClock` and `FakeIdGenerator` are
  queue-style: the test declares the values first (`clock.willReturn(...)`, `ids.generateIds(...)` or
  `ids.willReturnRandomIds()`), and an undeclared call fails loudly. Call `resetFake()` to clear.
- **Tests assert through the fake's assertion functions**, not by reaching into its internals.
  Repository fakes inherit them from `FakeRepository`: `assertContains`, `assertContainsId`,
  `assertDoesNotContain`, `assertDoesNotContainId`, `assertEmpty` (note: the `assertContains*` pair
  passes if **any** argument matches, so assert one element per call). Non-repository fakes ship their
  own (`events.assertPublished(UserCreated(id))`, `events.assertNothingPublished()`). They check
  outcomes only (what the fake now holds), never call counts or order of calls.
  Keep the port contract itself identical to the real adapter's.
- A Fake must pass the same **contract test** as the real adapter. Add behavior to the contract first,
  then make both implementations pass it.

## Application behavior tests

- One test class per use-case behavior area (`CreateUserTest`), exercising **everything below the
  use case**: aggregates, value objects, events, domain services. Do not unit-test those in
  isolation for ordinary behavior; cover them through the use case.
- **Class structure (required):** each test class declares one private fake per port, builds the service
  under test directly from those fakes (real code everywhere below it), and has a `@BeforeEach setUp()`
  that calls `resetFake()` on every fake, then the tests. No shared `TestApp`, base class or fixture.
  See the example in the `testing-with-fakes` skill. No Spring context, no Docker, runs in milliseconds.
- Pure domain unit tests are allowed only for intricate invariants or value-object parsing that is
  clumsy to reach through a use case.
- Cover: happy path, each business-rule rejection (assert the domain exception type), idempotency,
  emitted domain events, and persistence outcome via the fake.
- Use test mothers/builders from `<context>/mother` (`UserMother`, `ClockMother`), not repeated constructors.
- Coroutines: use `runTest` from `kotlinx-coroutines-test`.
- Naming: `` `method_when<conditions>_should<result>` `` or plain-language backtick names that state
  the behavior. Be consistent within a context.

## Adapter integration tests (`src/integrationTest/kotlin`)

- **Persistence**: extend the port's contract test and run it against the Mongo adapter with
  Testcontainers (`MongoDBContainer`, pinned image tag, never `latest` in committed tests).
  Share one container per test run. Also assert the document shape and indexes the adapter owns.
- **Outbound HTTP clients**: WireMock stubs the remote service. Cover success, 4xx, 5xx, timeout,
  malformed body, and request shape (path, headers, auth, body).
- **Web adapters**: `@WebFluxTest`/`WebTestClient` with real controllers, real exception handlers and
  security config, and use cases built on fakes. Assert status, body, error code, validation and
  auth (`mockJwt()` for the resource server).
- **Wiring smoke test**: one `@SpringBootTest` that boots the full context with Testcontainers to
  catch bean wiring and configuration errors.
- Never mock the thing the adapter exists to talk to.

## Quality bar

- Tests fail for the right reason: break the behavior and see red before trusting a green.
- No `Thread.sleep`; use `runTest` virtual time or awaiting helpers.
- Tests are independent and order-agnostic; no shared mutable state between tests.
