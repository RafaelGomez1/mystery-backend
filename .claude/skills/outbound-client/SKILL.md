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
- Map 4xx/5xx/timeouts to explicit failure types the use case can reason about; no raw
  `WebClientResponseException` crossing the port.
- Observability: Micrometer timer/counter per client call; no PII in tags or logs.
- Tests: WireMock covering success, 4xx, 5xx, timeout, malformed body and exact request shape,
  plus the port's contract test if the port has stateful behavior (see `adapter-testing`).
- Provide a `Fake<Port>` for application tests with hooks to simulate each failure.
