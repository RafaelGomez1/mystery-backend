---
name: outbound-client
description: Outbound REST client adapters over WebClient (timeouts, error mapping, DTO isolation, WireMock tests). Use when integrating an external HTTP service.
---

- Define the port in `application/port` in domain language (`PaymentGateway.charge(...)`);
  the adapter lives in `<context>/infrastructure/client`.
- External DTOs stay private to the adapter. Map to domain types at the boundary with an
  anti-corruption mapper; unknown or malformed fields become a clear adapter failure.
- Build `WebClient` from `WebClient.Builder` in `infrastructure/config`; base URL, timeouts and
  credentials come from `@ConfigurationProperties`, never hard-coded, never logged.
- Always set connect/response timeouts. Retry only idempotent calls, with bounded attempts
  and backoff. Propagate coroutine cancellation.
- **Errors: let them bubble up by default.** The adapter does not catch `WebClientResponseException`,
  timeouts or connection errors, and never throws a domain exception: they propagate unchanged to
  `GlobalExceptionHandler` (`500`), as with database adapters (`.claude/rules/error-handling.md`).
- **Exception, decided per use case:** only when a use case must behave differently for a specific
  remote outcome (for example a remote `404` that means "not found" or a `409` that means "already exists"),
  the adapter handles that one outcome and expresses it in the **port's return type** (`T?` or a small
  sealed result type), never as a domain exception. The use case then decides what it means, and raises the
  model's sealed exception itself if it is a business failure. Catch the specific status/type only,
  never `Throwable`/`Exception`, and rethrow everything else. State in the port's KDoc why this outcome
  is handled.
- Observability: Micrometer timer/counter per client call; no PII in tags or logs.
- Tests: WireMock covering success, 4xx, 5xx, timeout, malformed body and exact request shape
  (assert unhandled failures surface unchanged, and any outcome the port models comes back as the declared return value),
  plus the port's contract test if the port has stateful behavior (see `adapter-testing`).
- Provide a `Fake<Port>` for application tests with hooks to simulate each failure.
