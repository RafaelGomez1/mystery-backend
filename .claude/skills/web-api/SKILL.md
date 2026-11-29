---
name: web-api
description: WebFlux driving adapters, request/response contracts, validation, security and error mapping. Use when adding or changing endpoints, DTOs, controllers or error responses.
---

- One controller per operation (`Create<Noun>Controller`, `Get<Noun>Controller`), `suspend`
  handler functions, depending only on the use case class and mappers.
- Request/response DTOs live in `infrastructure/web` and are separate from commands and domain
  types. Map explicitly. Validate request **shape** with Jakarta Validation; business rules
  stay in the domain.
- Status codes: create returns `201` with a `Location` (or `202` when processing is
  asynchronous), reads `200`, missing resource `404`, validation `400`, auth `401`/`403`,
  business-rule violation `409` or `422` as decided per rule, unexpected `500`.
- Keep a single error contract (`timestamp`, `code`, `message`). Messages are short stable
  constants; ids, values and causes go to logs only. Never return `exception.message`.
- Errors: each context has one `@Component` `<Context>ExceptionHandler` mapping its sealed
  domain exception to status/code/message with an exhaustive `when`; a `GlobalExceptionHandler`
  handles validation, security and the unexpected fallback. Controllers have no `try/catch`.
- Security: the app is an OAuth2 resource server. Authorize per endpoint in the security
  configuration; never trust identity from request bodies, take it from the JWT.
- Test with `WebTestClient` and fakes (see `adapter-testing`). Document the contract in
  OpenAPI if/when the project adopts it; if a spec file exists, update it before the code.
