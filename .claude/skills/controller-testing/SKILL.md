---
name: controller-testing
description: Controller tests through a WebFlux slice (@WebFluxTest + WebTestClient) with the command/query handler as a @MockitoBean: the happy path asserts the entire payload strictly, and every error condition is checked through the real exception handlers. Use when adding or changing a controller, an endpoint, its payloads or its error responses.
---

Read `.claude/rules/testing.md` and `.claude/rules/error-handling.md`.

## Why a web slice
Errors are produced by the `@RestControllerAdvice` handlers (`<Model>ExceptionHandler`, `GlobalExceptionHandler`), which
only run when a request goes through the web layer. So a controller is **never tested by calling its method**: use
the WebFlux equivalent of `@WebMvcTest`, `@WebFluxTest` with `WebTestClient`. These tests need a Spring context but
**no Docker**. They live in `src/integrationTest/kotlin/.../<context>/<module>/infrastructure/rest/<operation>/` (mirroring the controller's package) and are
named `<Operation>ControllerTest`. A test spanning several operations of a module (for example security) sits in `.../infrastructure/rest/`.

## Mocks are allowed here, and only here
The **command/query handler** (the only thing a controller depends on) is a `@MockitoBean`. This is the single place
Mockito is permitted (see `testing.md`):
- Mock **command/query handlers** (and the shared `Clock` in the base class). Never ports, use cases, aggregates,
  value objects or exception handlers.
- The controller test proves the web contract: request to command mapping, response payload, error responses.
  Business behavior is proven by the application tests, so do not re-test it here.
- Everything else in the slice is real: controller, its mapper (the controller creates it itself), security
  configuration, both exception handlers (`<Model>ExceptionHandler`, `GlobalExceptionHandler`).
- Needs `mockito-kotlin` (`whenever`, `verifyBlocking`) on the `integrationTest` classpath. Pin its version in
  `build.gradle.kts` (Spring Boot does not manage it) and confirm Mockito itself comes in through the Spring test starters.

## Base class: `AbstractControllerTest` (once, in `src/integrationTest/kotlin/.../shared/rest/`)
Holds only what every controller test needs: real security and global handler, the `WebTestClient`, a fixed clock
(the handlers stamp `timestamp` from the `Clock` port), and an authenticated-client helper. No per-test
`@TestConfiguration`.
```kotlin
@Import(SecurityConfiguration::class, GlobalExceptionHandler::class)
abstract class AbstractControllerTest {
    @Autowired
    protected lateinit var client: WebTestClient

    @MockitoBean
    protected lateinit var clock: Clock

    @BeforeEach
    fun stubClock() {
        whenever(clock.now()).thenReturn(NOW)
    }

    /** A client carrying a valid JWT; use plain `client` for the unauthenticated (401) case. */
    protected fun authenticated(): WebTestClient = client.mutateWith(mockJwt())

    protected companion object {
        val NOW: OffsetDateTime = OffsetDateTime.parse("2026-11-29T10:00:00Z")
        const val NOW_JSON = "2026-11-29T10:00:00Z"
    }
}
```
Keep it this small. Do not add helpers for request building or assertions until three tests need the same one.

## A controller test class
One class per controller (or per operation). Declare the command/query handlers the controller injects as
`@MockitoBean` and import the model's exception handler. Nothing else is needed: the mapper is created by the
controller.
```kotlin
@WebFluxTest(controllers = [CreateUserController::class])
@Import(UserExceptionHandler::class)
class CreateUserControllerTest : AbstractControllerTest() {
    @MockitoBean private lateinit var handler: CreateUserCommandHandler   // every handler the controller injects

    // tests below
}
```
Verify on first use: the `@WebFluxTest` import (Spring Boot 4 moved test slices into modular packages), that `@Import`
on the abstract base is picked up by subclasses (otherwise repeat it on each subclass), that the `@MockitoBean`
field in the base class is processed, and the strict JSON comparison API of the Spring version in use
(`JsonCompareMode.STRICT` in recent versions).

## Happy path: the whole payload, strictly
One test per operation. Stub the handler with an aggregate built by its test mother (every field explicit, so the
expected JSON is literal; see `test-mothers`), assert status, relevant
headers and the **entire** body with a strict JSON comparison (any added, removed or renamed field fails), and
verify the controller passed the right command.
```kotlin
@Test
fun `creating a user returns 201 and the created user`() = runTest {
    whenever(handler.handle(CreateUserCommand(name = "Ada", email = "ada@example.com")))
        .thenReturn(
            UserMother.random(
                id = UserIdMother.of("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"),
                name = UserNameMother.of("Ada"),
                email = EmailMother.of("ada@example.com"),
                createdAt = NOW,
            ),
        )

    authenticated()
        .post().uri("/users")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("""{"name": "Ada", "email": "ada@example.com"}""")
        .exchange()
        .expectStatus().isCreated
        .expectHeader().contentType(MediaType.APPLICATION_JSON)
        .expectBody().json(
            """
            {
              "id": "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10",
              "name": "Ada",
              "email": "ada@example.com",
              "createdAt": "2026-11-29T10:00:00Z"
            }
            """,
            JsonCompareMode.STRICT,
        )

    verifyBlocking(handler) { handle(CreateUserCommand(name = "Ada", email = "ada@example.com")) }
}
```
- Write the request and the expected response as **literal JSON in the test**, never built from the generated DTOs:
  otherwise a DTO or spec change would change both sides and the test would still pass.
- The stubbed command doubles as the check that the request was mapped correctly: an unmatched call returns `null`
  and the test fails.

## Error conditions: every one, with the full body
Each test asserts the status **and** the full error body (`timestamp`, `code`, `error`) strictly. Arrange the
condition by making the mocked handler throw the exception, so the real exception handlers answer.

| Condition | How to trigger it | Expected |
| --- | --- | --- |
| Each subclass of the model's sealed exception the operation can raise | `whenever(handler.handle(cmd)).thenThrow(EmailAlreadyTaken(email))` | the status/code/message from the model's exception handler |
| Each request validation rule in the spec (missing required field, wrong type, bad format, out of range) | send the invalid body (handler never reached) | `400` with `INVALID_REQUEST` |
| Malformed JSON, wrong content type | send it | `400` (or `415`) with the `ErrorResponse` shape |
| Unauthenticated | call with plain `client` | `401` |
| Not allowed (when the endpoint needs an authority) | `client.mutateWith(mockJwt())` without it | `403` |
| Unexpected failure | `thenThrow(IllegalStateException("database down"))` | `500`, `INTERNAL_SERVER_ERROR`, "Unexpected error", and the body must **not** contain "database down" |

```kotlin
@Test
fun `a taken email returns 409 with EMAIL_ALREADY_TAKEN`() = runTest {
    whenever(handler.handle(CreateUserCommand(name = "Bob", email = "ada@example.com")))
        .thenThrow(EmailAlreadyTaken(EmailMother.of("ada@example.com")))

    authenticated()
        .post().uri("/users")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("""{"name": "Bob", "email": "ada@example.com"}""")
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.CONFLICT)
        .expectBody().json(
            """{"timestamp": "$NOW_JSON", "code": "EMAIL_ALREADY_TAKEN", "error": "Email already taken"}""",
            JsonCompareMode.STRICT,
        )
}
```
This also proves handler precedence: a model failure is answered by its model handler, not the global one.
For validation failures also `verifyNoInteractions(handler)`: the request must be rejected before the handler.

### Coverage guard (once per model)
Fail when a sealed subclass is added without a controller scenario:
```kotlin
@Test
fun `every UserException subclass has a controller scenario`() {
    val covered = setOf(InvalidEmail::class, EmailAlreadyTaken::class)   // keep in sync with the tests above
    assertEquals(UserException::class.sealedSubclasses.toSet(), covered)
}
```

## Checklist
- `@WebFluxTest` + `WebTestClient`; real controller, real security config, real model handler, real global handler.
- Command/query handlers (and the base class's `Clock`) are `@MockitoBean`; no other mocks; no per-class `@TestConfiguration`.
- Shared setup lives in `AbstractControllerTest` and stays minimal.
- Happy path: status, headers, entire body, strict, literal JSON, command verified through the stub.
- Every sealed subclass, every validation rule, malformed body, 401, 403 where it applies, and the 500 fallback.
- Each error test asserts the full body; the 500 test asserts no internal detail leaks.
- Coverage guard for the model's sealed subclasses.
