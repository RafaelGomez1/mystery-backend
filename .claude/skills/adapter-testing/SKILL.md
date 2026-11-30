---
name: adapter-testing
description: Integration tests for adapters using Testcontainers (MongoDB) and WireMock (outbound HTTP) for persistence and client adapters; controller and E2E tests have their own skills. Use when adding or changing a persistence or client adapter.
---

Read `.claude/rules/testing.md`.

**Persistence (Testcontainers)**
- Test the adapter through its port: `save`, then `find`/`search`/`delete` for every criteria variant. The `integrationTest`
  source set sees the compiled `src/test` output, so it can reuse Fakes and test mothers.
- `MongoDBContainer` with a pinned tag (match production), one shared container per run
  (static/`companion object` or a shared `@TestConfiguration` with `@ServiceConnection`).
- Use a Spring Data MongoDB slice (`@DataMongoTest`) with the Testcontainers `@ServiceConnection` container and
  `@Import` the adapter class (it has no stereotype annotation; `@Import` registers a plain class as a bean), so the real `Jpa<Aggregate>Repository` is created; clean collections between tests.
  (Verify the slice picks up the coroutine repositories on first use.)
- Add adapter-specific tests: document shape, `toDocument()`/`toDomain()` round trip, driver failures surfacing unchanged (no domain exception), unique indexes, concurrent writes.

**Outbound HTTP (WireMock)**
- Start WireMock on a random port, build the adapter's `WebClient` with that base URL.
- Cover: 200 mapped to domain, 4xx mapped to the right failure, 5xx and timeout (use a
  delay beyond the client timeout), malformed body, and the exact request (path, query,
  headers, auth, body) via `verify(...)` on WireMock requests (WireMock's own verification, not a mock of our code).
- Reset stubs between tests.

**Controllers and end-to-end**: see `controller-testing` (WebFlux slice) and `e2e-testing` (whole application).

**Wiring smoke test**: a single `@SpringBootTest` booting the whole context with Testcontainers.

Naming: `<UseCaseOrAdapter>_should<ExpectedResult>`. Never use `latest` image tags in
committed tests. Requires Docker; if it is unavailable, say so instead of skipping silently.
