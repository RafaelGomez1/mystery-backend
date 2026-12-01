---
paths:
  - "src/main/**"
---

# Error handling

Flow: an aggregate, value object or use case throws a subclass of the model's sealed exception ->
it propagates untouched through the handler, the use case and the controller -> the model's
`<Model>ExceptionHandler` (`@RestControllerAdvice`) maps it to the generated
`<Model>ErrorResponse` -> anything else reaches `GlobalExceptionHandler` (`500`).
Templates are in the `web-api` skill.

## Throwing (domain and application)

- One `sealed class <Model>Exception(message: String) : RuntimeException(message)` **per model**
  (aggregate), in `<context>/<module>/domain/exception`. Concrete subclasses are the business failures of
  that model (`EmailAlreadyTaken`, `CaseAlreadySolved`).
- Aggregates, value objects and use cases signal business failures **only** by throwing a subclass
  of the model's sealed exception. Never `IllegalArgumentException`/`IllegalStateException` for a
  business rule. `require`/`check` are for programmer errors and surface as `500`.
- The exception message is technical (ids, values, cause). It is for logs, never for clients.
- No HTTP types and no client-facing text in domain or application.
- **Database (persistence) adapters never throw domain exceptions and never catch or translate anything.**
  Whatever they throw (duplicate key, locking failure, timeout, connection error) bubbles up unchanged and
  becomes `500` through `GlobalExceptionHandler`. Rules that depend on stored state (uniqueness, existence)
  are checked in the use case/domain before saving; a unique index is only a safety net, so a concurrent
  duplicate surfaces as `500`, not `409`. Stored data that violates a domain rule is a data error
  (`IllegalStateException` from the adapter's `toDomain()`), not a business failure.
- **One exception: the transaction runner** (`shared/database/MongoTransactionRunner`) catches, because Mongo asks
  clients to retry a transaction that failed with the `TransientTransactionError` label (a write conflict). It retries a
  bounded number of attempts, only at the outermost transaction, and rethrows every other failure, the last transient
  one after the final attempt, and `CancellationException`. Repositories still never catch.
- **Outbound client adapters follow the same default: let failures bubble up** (no catching, no domain
  exceptions). Exception, decided per use case: when a use case needs to react to a specific remote outcome, the
  adapter returns it through the port's type (`T?` or a sealed result) and the use case raises the model's
  sealed exception. See the `outbound-client` skill.

## Handling (rest adapter only)

- **Controllers handle no errors.** No `try/catch`, no `runCatching`, no error mapping. They
  return the generated success type, so they never need `ResponseEntity<*>`.
- **One `<Model>ExceptionHandler` per sealed exception**, a `@RestControllerAdvice` in
  `<context>/<module>/infrastructure/rest` (directly, shared by all its operation packages) with a single `@ExceptionHandler(<Model>Exception::class)`
  function. It maps with an **exhaustive `when` and no `else`** and returns the generated
  `ResponseEntity<<Model>ErrorResponse>` (status, `code`, short `error` message). Adding a
  subclass must fail compilation until it is mapped.
- **The contract is the OpenAPI spec.** `ErrorResponse` (`timestamp`, `code`, `error`) covers
  request-level and unexpected failures; `<Model>ErrorResponse` with its own `<Model>ErrorCode`
  enum covers model failures. A new sealed subclass means: add the enum value and document the
  response on the operations that can raise it in `openapi.yaml`, regenerate, then map it.
- Client messages are short stable constants. Never return `exception.message`. Log the technical
  detail once, in the handler (`warn` for business failures, `error` with stack trace for unexpected).
- `timestamp` comes from the `Clock` port, so rest tests stay deterministic.
- **Precedence matters.** Spring uses the first advice (by order) that has any matching handler, so
  `<Model>ExceptionHandler` is `@Order(Ordered.HIGHEST_PRECEDENCE)` and `GlobalExceptionHandler` is
  `@Order(Ordered.LOWEST_PRECEDENCE)`, otherwise the global `Exception` handler would shadow
  the model handlers. Model handlers need no scoping: each only handles its own sealed type.

## Global fallback

One `GlobalExceptionHandler` (`@RestControllerAdvice`, lowest precedence) for request validation
(`WebExchangeBindException`, `ServerWebInputException`, constraint violations -> `400` with
`ErrorResponse`) and `Exception` -> `500` "Unexpected error". Authentication and authorization
failures (`401`/`403`) are written by the security configuration (entry point and access-denied
handler) using the same `ErrorResponse` shape.

## Coroutines

Never use stdlib `runCatching` or `catch (e: Throwable/Exception)` in suspend code: they swallow
`CancellationException`. If a use case or adapter must catch, catch the specific type and rethrow
anything else.

## Tests

- Application tests assert the exact subclass: `assertFailsWith<EmailAlreadyTaken> { ... }`.
- Each `<Model>ExceptionHandler` has a test covering every subclass (status, code, message).
- A web slice test proves precedence: a model failure is answered by its model handler (not the
  global one), and an unexpected exception returns `500` "Unexpected error".
