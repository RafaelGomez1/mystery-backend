---
name: web-api
description: WebFlux driving adapters, request/response contracts, validation, security and error handling with respondCatching and per-model error mappers. Use when adding or changing endpoints, DTOs, controllers or error responses.
---

Error rules are in `.claude/rules/error-handling.md`. Templates:

## Controller
One controller per operation (`Create<Noun>Controller`), `suspend` handler, depending only on the
use case and mappers. The only error handling is `respondCatching` with the model's mapper.
```kotlin
@RestController
class CreateUserController(private val createUser: CreateUser) {

    @PostMapping("/users")
    suspend fun create(@Valid @RequestBody request: CreateUserRequest): ResponseEntity<Any> =
        respondCatching<UserException>(
            block = { createUser(request.toCommand()) },
            onSuccess = { ResponseEntity.status(HttpStatus.CREATED).body(it.toResponse()) },
            onError = UserErrorMapper::toResponse,
        )
}
```

## `respondCatching` helper (create once in `shared/infrastructure/web` when first needed)
Catches only the given type and rethrows everything else, so `CancellationException` and
unexpected errors are never swallowed. Never use stdlib `runCatching` here.
```kotlin
suspend inline fun <T, reified E : Throwable, R> respondCatching(
    block: () -> T,
    onSuccess: (T) -> R,
    onError: (E) -> R,
): R {
    val result = try { block() } catch (e: Throwable) { if (e is E) return onError(e) else throw e }
    return onSuccess(result)
}
```

## Per-model error mapper
Exhaustive `when`, no `else`: adding a subclass fails compilation until it is mapped. Client
messages are short stable constants; the exception message goes to logs only.
```kotlin
object UserErrorMapper {
    fun toResponse(e: UserException): ResponseEntity<Any> = when (e) {
        is InvalidEmail -> error(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", "Invalid email")
        is EmailAlreadyTaken -> error(HttpStatus.CONFLICT, "EMAIL_ALREADY_TAKEN", "Email already taken")
    }
    private fun error(status: HttpStatus, code: String, message: String): ResponseEntity<Any> =
        ResponseEntity.status(status).body(ErrorResponse(Instant.now(), code, message))
}
```

## Other conventions
- Request/response DTOs live in `infrastructure/web`, separate from commands and domain types; map
  explicitly. Validate request **shape** with Jakarta Validation; business rules stay in the domain.
- Status codes: create `201` with `Location` (or `202` if asynchronous), reads `200`, missing
  resource `404`, validation `400`, auth `401`/`403`, business failure per the mapper, unexpected `500`.
- One error contract (`timestamp`, `code`, `message`). One `GlobalExceptionHandler` for validation,
  security and the unexpected fallback.
- Security: OAuth2 resource server. Authorize per endpoint in the security configuration; take
  identity from the JWT, never from request bodies.
- Test with `WebTestClient` and fakes (see `adapter-testing`); cover every mapper subclass.
