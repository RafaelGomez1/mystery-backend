---
name: adapter-testing
description: Integration tests for adapters using Testcontainers (MongoDB) and WireMock (outbound HTTP), plus WebFlux slice tests. Use when adding or changing anything under infrastructure.
---

Read `.claude/rules/testing.md`.

**Persistence (Testcontainers + contract test)**
- Subclass the port's abstract contract test from `src/test` (the `integrationTest` source set sees the compiled `src/test` output).
- `MongoDBContainer` with a pinned tag (match production), one shared container per run
  (static/`companion object` or a shared `@TestConfiguration` with `@ServiceConnection`).
- Wire the adapter with `ReactiveMongoTemplate` from the container; clean collections between tests.
- Add adapter-specific tests: document shape, mapper round-trip, unique indexes, concurrent writes.

**Outbound HTTP (WireMock)**
- Start WireMock on a random port, build the adapter's `WebClient` with that base URL.
- Cover: 200 mapped to domain, 4xx mapped to the right failure, 5xx and timeout (use a
  delay beyond the client timeout), malformed body, and the exact request (path, query,
  headers, auth, body) via `verify(...)` on WireMock requests (WireMock's own verification, not a mock of our code).
- Reset stubs between tests.

**Web (WebFlux slice)**
- `@WebFluxTest` + `WebTestClient` with real controllers, real `<Model>ExceptionHandler`s, real `GlobalExceptionHandler`,
  real security config; use cases built on fakes and exposed as beans.
- Assert status code, body, stable error code/message, validation errors, and 401/403 with
  `mockJwt()`.

**Wiring smoke test**: a single `@SpringBootTest` booting the whole context with Testcontainers.

Naming: `<UseCaseOrAdapter>_should<ExpectedResult>`. Never use `latest` image tags in
committed tests. Requires Docker; if it is unavailable, say so instead of skipping silently.
