---
paths:
  - "src/main/**"
---

# Error handling

Flow: an aggregate, value object or use case throws a subclass of the model's sealed exception
-> the controller catches **only that sealed type** with `respondCatching` -> the model's
`<Model>ErrorMapper` turns it into an HTTP response. Anything else is unexpected and goes to the
global fallback (`500`). Code templates are in the `web-api` skill.

## Throwing (domain and application)

- One `sealed class <Model>Exception(message: String) : RuntimeException(message)` **per model**
  (aggregate), in `<context>/domain/exception`. Concrete subclasses are the business failures of
  that model (`EmailAlreadyTaken`, `CaseAlreadySolved`).
- Aggregates, value objects and use cases signal business failures **only** by throwing a subclass
  of the model's sealed exception. Never `IllegalArgumentException`/`IllegalStateException` for a
  business rule. `require`/`check` are for programmer errors and surface as `500`.
- The exception message is technical (ids, values, cause). It is for logs, never for clients.
- No HTTP types and no client-facing text in domain or application.
- Adapters translate *expected* infrastructure outcomes (for example a duplicate-key error) into the
  model's exception. Every other infrastructure failure propagates and becomes `500`.

## Catching (web adapter only)

- Controllers use `respondCatching<<Model>Exception>(block, onSuccess, onError)`. It catches only
  the given type and rethrows everything else.
- **Never** use stdlib `runCatching`, `catch (e: Throwable)` or `catch (e: Exception)` in suspend
  code: they swallow `CancellationException` and break structured concurrency and timeouts.
- For `Mono`/`Flux` code (if any appears), use `onErrorMap`/`onErrorResume` on the specific type.
- One `<Model>ErrorMapper` per sealed hierarchy in `infrastructure/web`: an **exhaustive `when`
  with no `else`** returning status, stable error code and a short stable message. Adding a
  subclass must fail compilation until it is mapped.
- Client messages are short constants. Never return `exception.message`.
- Log the exception (with its technical message) once, where it is mapped.

## Global fallback

One `GlobalExceptionHandler` (`@RestControllerAdvice`) for request validation (`400`), security
(`401`/`403`) and anything unexpected (`500`, "Unexpected error"). No other advice classes.

## Tests

- Application tests assert the exact subclass: `assertFailsWith<EmailAlreadyTaken> { ... }`.
- Each mapper has a test that covers every subclass (status, code, message).
- Web slice tests assert status and error body for each business failure and for the fallback.
