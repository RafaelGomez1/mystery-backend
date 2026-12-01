---
name: web-api
description: OpenAPI-first WebFlux API: spec conventions, controllers implementing generated interfaces, per-model exception handlers and the global handler, security. Use when adding or changing endpoints, DTOs, controllers or error responses.
---

Error rules are in `.claude/rules/error-handling.md`. The contract is `openapi.yaml`.

## Workflow (spec first)
1. Edit `src/main/resources/static/openapi.yaml`: the operation, request/response schemas, and
   every error response the operation can return.
2. Regenerate: `./gradlew openApiGenerate`. Generated interfaces and DTOs are never edited by hand.
3. Implement the controller against the generated interface, then the handler mapping for any new
   error.

> Generation is configured in `build.gradle.kts` (plugin `org.openapi.generator`, generator
> `kotlin-spring` with `useSpringBoot4`, `reactive`, `interfaceOnly`, `useTags`, `useResponseEntity=false`,
> `skipDefaultInterface`). Output goes to `build/generated/openapi` and is compiled into `main`.
> Packages: `mystery.game.backend.infrastructure.api` (interfaces) and
> `mystery.game.backend.infrastructure.contract` (DTOs). The setup has not been run yet: after the first
> `./gradlew openApiGenerate`, read the generated interface and adjust the templates below to its
> real signatures. Never hand-write API DTOs as a substitute if generation fails; fix the build.

## API docs UI (Scalar)
- `com.scalar.maven:scalar-webflux` (Scalar's standalone module, no springdoc) serves the UI at `/scalar`.
  `scalar.url=/openapi.yaml` (in `application.properties`) makes it render **our spec**, which WebFlux
  serves from `static/`. No spec is derived from code, so never add documentation annotations
  (`@Operation`, `@Schema`, `@ApiResponse`) to controllers or DTOs; change `openapi.yaml`.
- Scalar's UI is locked down in `application.properties` (telemetry off, developer tools hidden, test-request
  and client buttons hidden). Read the `scalar.*` lines there before changing them, and do not re-enable
  anything without asking.
- The docs are public in every environment. `SecurityConfiguration`
  (`mystery.game.backend.shared.security`) permits `/scalar`, `/scalar/**` and `/openapi.yaml` and requires a
  valid JWT for everything else. Because defining one `SecurityWebFilterChain` makes Boot's default
  chain back off, keep the final `anyExchange().authenticated()`; never remove it.
- The JWT decoder needs a key source: set `spring.security.oauth2.resourceserver.jwt.jwk-set-uri` (or
  `issuer-uri`) per environment. The `local` and `test` profiles hold a placeholder. In web tests use
  `mockJwt()` rather than real tokens.
- Scalar documents Spring Boot 3.x support only; verify behavior on Boot 4 when upgrading the module.

## Spec conventions
- Tag every operation uniquely (named after the operation) so the generator emits one interface
  per operation and each controller implements exactly one. Verify the generated output once wired.
- Success responses use the generated DTO; keep requests flat unless the spec wraps them.
- **Declare the success response first** on each operation: with `useResponseEntity=false` the generated
  method returns the plain success type and is annotated `@ResponseStatus` with the status of the
  first declared response. Error responses are declared after it and are produced by exception handlers.
- Errors: `ErrorResponse` (`timestamp`, `code`, `error`) for request-level and unexpected failures;
  `<Model>ErrorResponse` with its own `<Model>ErrorCode` enum for each model's failures. Document
  these on every operation that can raise them.
- Status codes: create `201` (or `202` if asynchronous), reads `200`, missing resource `404`,
  validation `400`, auth `401`/`403`, business failures `409`/`422` per rule, unexpected `500`.

## Controller
One controller per operation (`Create<Noun>Controller`), implementing the generated interface, in its own package
`<context>/<module>/infrastructure/rest/<operation>/` together with its mapper and any code only that operation uses
(the module's `<Model>ExceptionHandler` and mappers shared by several operations go directly in `rest/`). Copy
the generated method signature exactly. No error handling, no business rules.
```kotlin
@RestController
class CreateUserController(
    private val handler: CreateUserCommandHandler,   // the only injected dependency: a bean
) : CreateUserApi {

    private val mapper = UserApiMapper()             // plain logic: created here, not a bean

    // plain success type; the 201 comes from the generated @ResponseStatus
    override suspend fun createUser(request: CreateUserRequest): UserResponse =
        mapper.toResponse(handler.handle(mapper.toCommand(request)))
}
```
Controllers depend on the command/query **handler**, never on a use case or a repository. The mapper has no
annotation and no state; if several controllers need it, each creates its own (or make it a Kotlin `object`).
Generated types stay in `infrastructure/rest`: map them to commands/queries and back with an explicit
mapper; they never enter application or domain. Validate request **shape** with Jakarta Validation
in the spec (generated constraints); business rules stay in the domain.

## Per-model exception handler
One per sealed exception. Exhaustive `when`, no `else`. Highest precedence so the global handler
cannot shadow it. Client messages are stable constants; the exception message goes to logs only.
```kotlin
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class UserExceptionHandler(private val clock: Clock) {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(UserException::class)
    fun handle(e: UserException): ResponseEntity<UserErrorResponse> {
        log.warn("User operation failed: {}", e.message)
        return when (e) {
            is InvalidEmail -> respond(HttpStatus.BAD_REQUEST, UserErrorCode.INVALID_EMAIL, "Invalid email")
            is EmailAlreadyTaken -> respond(HttpStatus.CONFLICT, UserErrorCode.EMAIL_ALREADY_TAKEN, "Email already taken")
        }
    }

    private fun respond(status: HttpStatus, code: UserErrorCode, error: String) =
        ResponseEntity.status(status).body(UserErrorResponse(clock.now(), code, error))
}
```

## Global handler
```kotlin
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
class GlobalExceptionHandler(private val clock: Clock) {
    // WebExchangeBindException / ServerWebInputException / constraint violations -> 400 ErrorResponse
    // Exception -> log with stack trace, 500 ErrorResponse(code = INTERNAL_SERVER_ERROR, error = "Unexpected error")
}
```
Security: 401/403 come from the security configuration (entry point and access-denied handler),
writing the same `ErrorResponse`. Authorize per endpoint; take identity from the JWT, never from
request bodies.

## Tests
`WebTestClient` with fakes (see `adapter-testing`): success status and body, validation `400`,
every subclass through its handler, the `500` fallback, and a precedence test proving the model
handler answers model failures.
