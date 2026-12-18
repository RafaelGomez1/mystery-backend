# Mystery backend

Kotlin / Spring Boot backend for the mystery game. Stack (see `build.gradle.kts`):
Kotlin 2.4, Java 25 toolchain, Spring Boot 4.2, WebFlux + coroutines, reactive MongoDB,
OAuth2 resource server, Micrometer over OTLP (metrics) plus the OpenTelemetry Java agent in the image (traces, logs), New Relic
as today's OTLP backend, Jackson 3 (`tools.jackson`), Testcontainers.

Base package: `mystery.game.backend`.

## Non-negotiable principles

1. **DDD.** Model the business in the domain layer: aggregates, entities, value objects,
   domain events, domain services, domain exceptions. Use the ubiquitous language of the
   mystery game in code, tests and docs.
2. **Hexagonal architecture (ports and adapters).** The domain and application layers know
   nothing about Spring, Mongo, HTTP, Jackson or any other framework. Adapters depend inward,
   never the reverse.
3. **No mocking libraries, with one exception.** No Mockito, no MockK. Every driven port has a hand-written
   **Fake** (in-memory, deterministic). The only exception: controller tests (`src/integrationTest`) declare the
   command/query handler as a `@MockitoBean`. See `.claude/rules/testing.md`.
4. **Application tests are behavior tests that span the boundary.** A "create user" test
   drives the command handler through its public API with fakes for the ports and asserts on
   outcomes. It exercises the handler, use case, aggregates, value objects, domain events and domain
   services together, not one class in isolation.
5. **Handlers, plain-object logic, minimal beans.** Each use case has its own package in `application`
   with a command/query, a command/query **handler** (takes the ports, builds the use case as a `private val`,
   turns raw input into value objects) and the use case. Only port **adapters** and **handlers** are Spring beans,
   declared in one `<Module>Dependencies` configuration per module. Use cases, mappers and domain services are
   created with `X(dependencies)` where needed, never injected.
6. **Object mothers.** Every value object and aggregate has a mother in `src/test` built on Kotlin Faker
   (`random()`, explicit overrides). Tests never repeat constructors.
7. **Adapters are tested against real things.** Persistence adapters with Testcontainers, through their port only
   (the Spring Data repository just for corrupt documents and stored-shape reads, never `ReactiveMongoTemplate`),
   outbound HTTP clients with WireMock. Controllers are tested through a WebFlux slice (strict happy-path
   payload, every error response); E2E tests cover happy-path client journeys only.

## Package layout (feature-first)

```
mystery.game.backend.<context>.<module>/      e.g. investigation.investigation, investigation.board, cases.catalogue, cases.document
  domain/          pure Kotlin: aggregates, value objects, events, exceptions, domain services, and the driven (outbound)
                   ports (repositories, gateways, publishers, Clock, IdGenerator) directly in this package
  application/     one package per use case (command/query, handler, use case); pure Kotlin
    <use-case>/    e.g. create/: CreateUserCommand, CreateUserCommandHandler, UserCreator
  infrastructure/  technical names only (`rest`, `database`, `client`, `config`, `generator`...), never `web` or `persistence`
    rest/          driving adapters over HTTP; the module's <Model>ExceptionHandler sits directly here
      <operation>/ one package per REST operation, like the application use cases (`create/`, `record/`, `search/`):
                   its controller implementing the generated OpenAPI interface, its mapper, and any code only it uses
    database/      Spring Data MongoDB: Jpa* documents + conversion extension functions, CoroutineCrudRepository interfaces, port adapters
    client/        outbound HTTP adapters (WebClient)
    config/        <Module>Dependencies: the one @Configuration declaring the module's beans (adapters and handlers)
mystery.game.backend.shared/   cross-cutting: shared kernel types and the shared `rest/` (GlobalExceptionHandler), `database/`
                   (TransactionRunner adapter), `observability/` (the abstract `MetricRecorder` and the concrete
                   `<Area>Observability` metric classes, no port), `security/` and `config/`
```

Test packages mirror the main ones (`.../infrastructure/rest/<operation>/`, `.../infrastructure/database/`). Code shared by
several operations goes up to `rest/`; an operation package never imports another operation package.

Details are in `.claude/rules/architecture.md` (layers, ports), `.claude/rules/error-handling.md`
(exceptions and HTTP mapping) and `.claude/rules/testing.md`; code templates are in the
`domain-patterns`, `web-api` and `testing-with-fakes` skills.

## Source sets and commands

| Source set | Contents | Command |
| --- | --- | --- |
| `src/main/kotlin` | production code | `./gradlew build` |
| `src/test/kotlin` | domain + application behavior tests (fakes only, no Docker), plus the shared test support: Fakes (`<context>/<module>/fakes`), test mothers (`<context>/<module>/mother`) | `./gradlew test` |
| `src/integrationTest/kotlin` | controller tests (WebFlux slice, strict payloads, every error) and adapter tests (Testcontainers, WireMock) | `./gradlew integrationTest` |
| `src/e2eTest/kotlin` | end-to-end tests: the whole app on a random port, called over HTTP, happy-path client journeys only | `./gradlew e2eTest` |
| `src/main/resources/static/openapi.yaml` | API contract; generates interfaces and DTOs into `build/generated/openapi`; rendered by Scalar at `/scalar` | `./gradlew openApiGenerate` (also runs before `compileKotlin`) |

`integrationTest` and `e2eTest` see `main` and the compiled `src/test` output, so they reuse the Fakes
and mothers. Adapter integration tests and E2E tests need Docker; controller tests do not. MongoDB must be a replica set
everywhere (transactions fail on a standalone `mongod`). Existing baseline: `FakeClock`,
`FakeIdGenerator`, `FakeTransactionRunner` (`shared/fakes`), `RecordedMetrics` (`shared/observability`: the real observability classes over a
`SimpleMeterRegistry`) and `ClockMother` (`shared/mother`).

## Workflow

- `/grill-me <request>`: interview that settles the open design decisions, then writes the plan to `docs/plans/`.
- `/implement-feature <plan file|request>`: test-first in vertical slices (handler, controller, adapter, E2E), then
  loops through `verify full` and the `architecture-reviewer` agent until clean; refactor candidates are reported, not applied.
- `/review [base ref]`: read-only adversarial review by the `architecture-reviewer` agent.
- `/verify [scope|full]`: run the checks and report honestly.
- `/systematic-debugging`: root cause before any fix; also loads by itself on any failure.

Plan, then implement the smallest change, then run the checks and read the output before
saying anything is done. A person reviews and merges.

## Hard rules

- Never read, print or commit secrets (`local.env`, `.env*`, keys, tokens, connection strings).
- Configuration: `src/main/resources/application.properties` is the only main property file and holds placeholders only, no secrets and
  no per-profile files. Required values have no default (a missing one stops the startup): `MONGO_DB_CONNECTION_STRING`, `MONGO_DB_NAME`,
  `JWT_JWK_SET_URI`, `JWT_ISSUER` (the token's `iss`, with its trailing slash), `JWT_AUDIENCE`, `JWT_ID_TOKEN_AUDIENCE` (the SPA client id, the `aud` of the ID token sent to `POST /v1/api/users`), `JWT_ADMIN_CLIENT_ID` (the client id of the Auth0 machine-to-machine admin application, the `azp` of its client-credentials tokens), `OTEL_EXPORTER_OTLP_ENDPOINT` (the OTLP/HTTP base URL without a trailing slash, for New Relic `https://otlp.nr-data.net:4318` or the EU `https://otlp.eu01.nr-data.net:4318`; metrics go to `<endpoint>/v1/metrics`), `OTEL_SERVICE_NAME` (the `service.name` of metrics, traces and logs), `INVITE_CODE_SIGNING_KEY` (at least 32 characters), `DO_SPACES_ENDPOINT`, `DO_SPACES_REGION`, `DO_SPACES_BUCKET`, `DO_SPACES_ACCESS_KEY`, `DO_SPACES_SECRET_KEY` (DigitalOcean Spaces, read by `DocumentClient`: path-style addressing, bucket private, objects at `<caseReference>/<cover|intro|characters|evidences|phone>/...`, shared by every purchased copy of a catalogue case; the `caseReference` is an 8 character code of `[A-Z0-9]`); `OTEL_EXPORTER_OTLP_HEADERS` is needed by any authenticated backend but not checked at startup (a secret, read from the environment by Micrometer and the agent; for New Relic `api-key=<license key>`; without it every export is rejected and only logged), `OTEL_RESOURCE_ATTRIBUTES` is optional (extra resource attributes such as `deployment.environment=prod`), `OTEL_METRICS_TEMPORALITY` is optional (defaults to `delta`, what New Relic expects; `cumulative` for a backend that needs it), `OTLP_METRICS_ENABLED` is optional (defaults to `true`; `false` exports no metrics), `OTEL_JAVAAGENT_ENABLED=false` turns the agent off in the image (the agent runs only in the Jib image, never in `bootRun`, the IDE or tests; the image sets `OTEL_METRICS_EXPORTER=none` because Micrometer owns every metric); `DO_SPACES_URL_VALIDITY` is optional (ISO-8601 duration of a signed document URL, defaults to `PT4H`); `JWT_USER_ID_CLAIM` is optional (defaults to `https://mystery.local/user_id`), `JWT_AUTHORIZED_PARTY` is optional (when set, only tokens whose `azp` is that client id are accepted) and `CORS_ALLOWED_ORIGINS` is optional (comma separated browser origins allowed to call the API, empty means none; locally `http://localhost:5173`), `COOKIE_SECURE` is optional (defaults to `true`: the per-investigation and per-role `part-<investigationId>-<role>` cookie (`role` is `lead`, `display` or `detective`) that identifies a registered member is only sent over HTTPS; set `false` only for local http; one cookie per investigation and role per browser, so the lead, display and detective seats of the same investigation coexist; every seat route requires the query parameter `seat=lead|display|detective`, which names the only cookie read (missing or invalid `seat`, no cookie of that role, or a token of another investigation or role is `401`, a role not allowed on the route is `403`); the cookie needs the frontend and the API on the same registrable domain (`SameSite=Lax`) and `credentials: 'include'` / `EventSource` `withCredentials: true`; the cookie is issued with `Path=/v1/api` so the browser sends it to every API path, and the seat is checked only when a seat route is called (the stream opens, the phone, the evidences or the characters are read); the seat carries its investigation, case and owner, and a seat endpoint derives what it reads from `authenticatedParticipant()`, never from the request; finishing (solving) the investigation closes every open stream after `investigation.ended` and abandoning it after `investigation.canceled`, the stream of a removed member, or of a replaced display, is closed within about 5 seconds by the feed's seat check); there are no open flags left: everything except the docs, the display and detective registrations, the seat-cookie routes listed in `investigation/members/infrastructure/security/SeatRoutes.kt` (`GET /v1/api/investigations/{id}`, `GET .../events`, `GET .../phone`, `GET .../evidences`, `GET .../board`, `GET .../members`, `GET .../intro`, `GET .../culprit` and `GET /v1/api/cases/{caseId}/characters`, the last naming its investigation in the `investigationId` query parameter, plus `POST .../intro/finish`, the first state-changing seat route, so the seat chain matches each route's HTTP method, `SeatRoute.method`; `GET .../board` and `GET .../members` are for the display and lead seats only, `GET .../intro` for the display seat only and `POST .../intro/finish` for the display and lead seats: any other seat gets `403` (`FORBIDDEN`), the role rule being `SeatRoute.roles` and `x-seat-roles` in `openapi.yaml`) needs the Bearer token. Twenty-three operations also need a scope in the token's `permissions` claim (Auth0 RBAC; named `<module>:<operation>`, listed in `shared/security/ScopeRules.kt` and as `x-required-scopes` in `openapi.yaml`, kept equal by `OpenApiScopesTest`); a token without it gets `403` (`FORBIDDEN`). `registerUser` and `recordInvestigationEvent` need no scope for now. The catalogue operations (`cases.catalogue`: create, publish, delete and search catalogue cases) need `catalogue:create`, `catalogue:publish`, `catalogue:delete` and `catalogue:search`, and storing and deleting the documents of a catalogue case (`cases.document`, `POST`/`DELETE /v1/api/catalogue/cases/{catalogueCaseId}/documents`, kinds `cover`, `character`, `evidence`, `phone` and `intro`; images are at most 10 MB, a phone recording 25 MB and the intro video 100 MB, an mp4 recognised by its `ftyp` box, whose upload peaks at about twice the file in heap) need `documents:store` and `documents:delete`; the intro of a case is outside its `stages`, mandatory on create (`intro` with an id and a title) and `publish` answers `409` (`INTRO_VIDEO_NOT_STORED`) until its video is stored; create, publish, delete and the two document operations accept only the admin token (an Auth0 client-credentials token of the admin application for the same API: `azp` is `JWT_ADMIN_CLIENT_ID`, `gty` is `client-credentials`, no user id claim, scopes in its space separated `scope` claim), so a user token gets `403` there whatever its `permissions`; search accepts a user token (`permissions`) or the admin token (`scope`); an admin token anywhere else gets `401` (`Caller` in `ScopeRules.kt`, `x-callers` in `openapi.yaml`); `POST /v1/api/catalogue/cases/{catalogueCaseId}/purchase` (module `cases.cases`: a lead user purchases a copy of a live catalogue case, the owner comes from the token) needs `catalogue:purchase`; `POST /v1/api/investigations/{investigationId}/intro/start` (the lead starts the intro video, recording `investigation.introStarted`) needs `investigations:start-intro`: a new investigation is on its intro until the Display or the lead finishes it, which unlocks stage 1, and nothing can be unlocked meanwhile (`409` `INTRO_NOT_FINISHED`). Real environments provide them as environment variables. `src/test/resources/application-test.properties` (profile `test`, set
  automatically for all Gradle test tasks) holds **dummy** values only and `local.env` is never loaded in tests, so tests never reach a real database
  (Mongo comes from Testcontainers).
- Running locally: put the variables in the untracked `local.env` in the project root, a plain env file of `NAME=value` lines, and pass that
  file to the IDE run configuration of `MysteryApplication` so they reach the process as real environment variables (IntelliJ: the EnvFile
  plugin's EnvFile tab, or the IDE's own env-file support if your version has it; not verified here). Spring resolves the `${...}` placeholders
  from them, so nothing in the code or the build knows about the file and nothing local ships. Example: `SPRING_PROFILES_ACTIVE=local`,
  `MONGO_DB_CONNECTION_STRING=<Atlas SRV URI, password URL-encoded>`, `MONGO_DB_NAME=mystery-local`,
  `JWT_JWK_SET_URI=http://localhost:9999/dummy-jwks.json`, `JWT_ISSUER=https://dummy.example.test/`, `JWT_AUDIENCE=https://api.mystery.local`, `JWT_ID_TOKEN_AUDIENCE=<the SPA client id>`, `JWT_ADMIN_CLIENT_ID=<admin M2M client id>`, `OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318`, `OTEL_SERVICE_NAME=mystery-local`, `OTLP_METRICS_ENABLED=false` (no collector locally),
  `INVITE_CODE_SIGNING_KEY=<any local string of 32+ characters>`, `DO_SPACES_ENDPOINT=<Spaces endpoint, https://<region>.digitaloceanspaces.com>`, `DO_SPACES_REGION=<region>`, `DO_SPACES_BUCKET=<bucket>`, `DO_SPACES_ACCESS_KEY` and `DO_SPACES_SECRET_KEY` (a dedicated development key, never the production one), `COOKIE_SECURE=false` (local http only). Use the exact variable names above (no dotted Spring names). For
  `./gradlew bootRun`, export the same variables in the shell first. Confirm the cluster host in the startup log (`org.mongodb.driver.cluster`).
  Spring Boot 4 name: `spring.mongodb.uri` (`spring.data.mongodb.uri` is no longer valid). Run `MysteryApplication`, not `TestMysteryApplication`:
  its Testcontainers connection overrides the connection string and the app would silently use Docker. Use a dedicated development cluster or
  database user: the database name is the only guard. `local.env` is gitignored and tools must not read or write it.
- Manual API requests live in `src/main/resources/requests` (IntelliJ HTTP client: `.http` files plus the shared `http-client.env.json`, environment
  `local`). They ship in the jar, so put tokens or other secrets only in `http-client.private.env.json` (gitignored), never in the shared file.
- Aggregates are immutable: state only as primary-constructor `val`s, every behavior returns a copy, no `var`/`private set`
  and no properties declared in the class body unless the user explicitly accepts them (`.claude/rules/architecture.md`).
- No code that only tests call: every public function of an aggregate, value object, port or use case must have a production
  caller (use case, adapter or other production code). Delete test-only code with its tests and add behavior only with its first
  production caller (`.claude/rules/architecture.md`).
- No explanatory comments. Names, types and small functions carry the meaning; add a comment only for a non-obvious
  *why* (a constraint, a workaround), never to restate what the code does, and never a header comment on every file or function.
- Domain and application code must not import `org.springframework.*`, `org.springframework.data.*`,
  `tools.jackson.*`, `org.mongodb.*` or `org.bson.*`.
- No `io.mockk` anywhere. `org.mockito` / `@MockitoBean` only in controller tests under `src/integrationTest`,
  and only to mock command/query handlers (and the `Clock` in the controller-test base class); never in `src/test` or `src/e2eTest`.
- Business failures are thrown only as a subclass of the model's sealed `<Model>Exception`.
  Controllers handle no errors: one `<Model>ExceptionHandler` per sealed exception maps it to the
  generated error response, and one `GlobalExceptionHandler` covers everything else
  (`.claude/rules/error-handling.md`). Client messages are short and stable; technical detail goes to logs.
- Beans: only port adapters and command/query handlers, declared with `@Bean` in `<Module>Dependencies` (the exception is the framework
  security and web wiring: `shared/security/SecurityConfiguration` (filter chain, token decoder, `AdminAccessTokenDecoder`, `IdTokenProfileExtractor`, authentication converter, CORS source),
  `investigation/members/infrastructure/security/MembersSecurityConfiguration` (the participant filter chain), `cases/catalogue/infrastructure/security/CatalogueAdminSecurityConfiguration` (the admin filter chain) and
  `shared/config/WebExchangeDependencies` (the exchange and cookie web filters), `shared/config/ObservabilityDependencies` (the `<Area>Observability` metric classes, apart from `SharedDependencies` because the `@DataMongoTest` slice imports that one and has no `MeterRegistry`) and `cases/document/infrastructure/config/DocumentMultipartLimits` (the multipart part and disk limits of the document upload)). No
  `@Component`/`@Service` on use cases, mappers, domain services or adapters; controllers depend on handlers, not use cases; the one extra a controller may inject besides its handler is `IdTokenProfileExtractor`. The ID token (`X-Id-Token`) is read only by `POST /v1/api/users`, never stored, logged, returned or put in an exception message.
- Use `suspend` functions and `Flow` for async code. Never block (`runBlocking`, `.block()`) in main code.
  Never use stdlib `runCatching` or `catch (Throwable/Exception)` in suspend code: it swallows cancellation.
- Value objects have private constructors and a `createOrElse(raw) { error }` factory; variants with
  different data are sealed types (`.claude/skills/domain-patterns`).
- OpenAPI-first: `src/main/resources/static/openapi.yaml` defines endpoints, requests, responses and
  error codes. Update it before the code; never hand-write API DTOs or endpoint interfaces.
- URLs follow `.claude/rules/api-urls.md`: `/v{n}/api/<module>/...`, nouns only except one trailing action verb as the last segment (`.../hints/{hintId}/reveal`), and no `public`/`internal`/`admin`/`private` in a path,
  the version written literally in each `openapi.yaml` path.
- Web is a driving adapter only: controllers implement generated interfaces and contain no business rules. The one exception is narrowing a response per seat role in the operation's mapper (`.claude/rules/architecture.md`).
