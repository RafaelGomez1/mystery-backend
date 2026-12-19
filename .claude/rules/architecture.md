---
paths:
  - "src/main/**"
---

# DDD and hexagonal architecture rules

Templates for value objects, sealed state and ports are in the `domain-patterns` skill.
Error handling is in `.claude/rules/error-handling.md`.

## Dependency direction

`infrastructure -> application -> domain`. Never the reverse. Adapters implement ports that
live directly in the `domain` package; the domain and application layers never name an adapter.

## Domain layer (`<context>/<module>/domain`)

- Pure Kotlin. No framework imports, no I/O, no `Clock.now()`/`UUID.randomUUID()` calls: time and ids arrive as
  parameters (provided by application through ports). No `suspend` anywhere **except in the port interfaces**
  (ports, in the `domain` package), whose functions are `suspend` because their adapters do I/O.
- **Value objects** for every id and domain concept (never raw `String`/`UUID`/`Int` in
  signatures). Constructors are private. The only way in is a `createOrElse(raw, onInvalid)`
  factory in the companion: it validates and, on failure, **throws the exception returned by the
  `onInvalid` lambda**, so the caller picks the error. See `domain-patterns`.
- **Model choices and state with sealed types.** When a concept has several variants that carry
  different data (status, outcome, result), use a `sealed interface`/`sealed class` with one
  subtype per variant holding exactly its own fields, and consume it with an exhaustive `when`
  (no `else`). Do not use an enum plus nullable fields or boolean flags.
- **Aggregates are immutable.** Every state is a `val` in the primary constructor; there is no `var`, no
  `private set` and no mutable collection. Every behavior (`accuse(...)`, `abandon(at)`) is an intention-revealing
  function that returns a **copy** of the aggregate with the change applied (`copy(...)`), and the caller keeps the
  returned value; a no-op transition returns `this`. Do not declare properties in the class body (backing state,
  caches, event lists) unless the user has explicitly approved that property. One repository per aggregate root.
  Reference other aggregates by id, never by object. Keep constructors private and use factories
  (`create(...)` for new, `restore(...)` for rehydration with no events). Equality is the data class equality.
- **No code that only tests call.** Every public function, property or class in `src/main` (aggregate behaviors, value
  object helpers, ports, use cases) must be reached from production code: a use case, an adapter or another production
  function. Something that only `src/test` (or `src/integrationTest`/`src/e2eTest`) calls is dead code: delete it
  together with its tests. Never keep a behavior "for later" or "for symmetry" (a `cancel` with no cancel use case, an
  `advanceTo` with no endpoint that advances); it is added in the change that adds its first production caller, test
  first. The only allowed exceptions are the framework entry points (`main`, controllers, `@Bean` methods, generated
  interfaces) and `restore(...)` factories called by the persistence adapter.
- **Domain events** are part of the aggregate's constructor state: `val events: List<<Model>Event>`. A factory or
  behavior returns a copy whose `events` has the new event appended; `restore` starts with an empty list. After
  saving the returned aggregate, the use case publishes its `events` and drops the aggregate. Persistence ignores `events`.
- **Domain services** only for rules that do not belong to a single aggregate. Stateless, pure.
- **Exceptions**: one sealed `<Model>Exception` per model, thrown for every business failure.
  See `error-handling.md`.
- **Ports always live in the domain layer**, directly in `<context>/<module>/domain` (no `port` sub-package), never in `application`. **Driven ports** are interfaces in the `domain` package, expressed in domain language
  (`UserRepository.save(user)`, not `insertDocument`). Include infrastructure concerns that must be
  deterministic in tests: `Clock`, `IdGenerator`, `DomainEventPublisher`.
- **Keep ports minimal.** A port function must pass all of these tests:
  1. a use case needs it today (no speculative functions);
  2. it cannot be expressed with the other functions already on the port;
  3. it is named for domain intent and returns domain types, never technology types.
- **Repository ports have exactly five allowed method names** (`<Aggregate>Repository`, one per aggregate root):
  - `save(aggregate)`: persists one **fully built aggregate** and returns nothing (`Unit`). It never receives
    loose value objects, primitives or partial data for the adapter to assemble: the use case builds the
    aggregate through its domain factory first, then saves it.
  - `find(criteria): T?`: returns one aggregate or `null`, taking a `Find<Aggregate>Criteria`.
  - `search(criteria): List<T>`: returns many aggregates (empty list when none), taking a
    `Search<Aggregate>Criteria`.
  - `delete(criteria)`: removes the aggregate(s) matching a `Delete<Aggregate>Criteria` and returns nothing.
  - `exists(criteria): Boolean`: answers whether any aggregate matches an `Exists<Aggregate>Criteria`. Use it instead of
    `find` whenever the use case only needs a yes/no and not the object (uniqueness checks, for example); the adapter
    maps it to a Spring Data `existsBy...` query, never to a fetch.
  - `find`, `search`, `delete` and `exists` each have **their own criteria type**: a `sealed interface` whose variants carry
    value objects (`ById`, `ByCode`, ...) and that every implementation (adapter and Fake) handles with an
    exhaustive `when`. A port has at most one of each. Paging, sorting and limits go in the search criteria.
    A criteria variant must be used by a use case today, like any port function.
  - No other names: no `findById`, `findAll`, `findBy*`, `existsBy*`, `update`, `count`. If a need does
    not fit, raise it instead of adding a method. Absence is `null` from `find`; the use case raises the
    model's sealed exception when absence is a business failure. Never a framework exception.

## Application layer (`<context>/<module>/application`)

- Pure Kotlin, no Spring annotations (wiring lives in `infrastructure/config`).
- **One package per use case**, inside the context's `application` package: `application/create/`,
  `application/confirm/`, `application/find/`. Each holds three pieces:
  - `<Verb><Noun>Command` / `Find<Noun>Query`: a plain data class of **raw** input (strings, numbers), no value objects.
  - `<Verb><Noun>CommandHandler` / `Find<Noun>QueryHandler`: the **driving port**. Its constructor takes **only the ports**
    the use case needs, plus, when the use case must change state owned by a sibling module, that module's command
    handler (see Cross-context rules). It builds the use case itself as a `private val` from those ports, turns the raw command
    into value objects with `createOrElse(raw) { <Model>Exception }`, and calls the use case. It is the only thing
    controllers depend on. Public function: `suspend fun handle(command)`.
  - the **use case** (a verb-agent noun in the ubiquitous language: `UserConfirmer`, `SuspectAccuser`, `CaseFinder`): one class,
    one public `suspend operator fun invoke(...)` taking **value objects**; orchestration only.
- The handler does parsing and delegation, nothing else (no rules, no loops over ports). The use case never sees raw input.
- A handler returns what its use case returns: `Unit`, the aggregate or a small result/view type; never framework types.
```kotlin
class ConfirmUserCommandHandler(repository: UserRepository) {
    private val confirmer = UserConfirmer(repository)

    suspend fun handle(command: ConfirmUserCommand) {
        val id = UserId.createOrElse(command.id) { InvalidUserId(command.id) }
        confirmer(id)
    }
}

class UserConfirmer(private val repository: UserRepository) {
    suspend operator fun invoke(id: UserId) {
        val user = repository.find(FindUserCriteria.ById(id)) ?: throw UserNotFound(id)
        user.confirm()
        repository.save(user)
    }
}
```
- Orchestration only: load, call domain behavior, save, publish events. **No business rules here.**
  If you are writing an `if` about the game rules, it belongs in the domain.
- **Dependency injection**: only **adapters of ports** and **command/query handlers** are beans (plus Spring's own
  stereotypes: controllers, exception-handler advices, configuration). Use cases, mappers, domain services and
  anything else that only performs logic are **never beans**: create them with `private val x = X(dependencies)` where
  they are needed (a handler builds its use case; a controller builds its mapper). Never annotate them with
  `@Component`/`@Service`.

## Infrastructure layer (`<context>/<module>/infrastructure`)

- `rest`: **OpenAPI-first.** `openapi.yaml` is the source of truth (URL rules: `.claude/rules/api-urls.md`); request/response DTOs and endpoint
  interfaces are generated from it and never hand-written. WebFlux controllers (one per operation:
  `Create*Controller`, `Get*Controller`) implement the generated interfaces and map generated types
  to commands/queries with explicit mappers; generated types never enter application or domain. A controller
  depends on its **command/query handler** only (the one exception: `shared/security/IdTokenProfileExtractor`, for the operation that reads the ID token, today `POST /v1/api/users`), and creates its mapper as a `private val` (the mapper is not a bean).
  Controllers have no error handling and no business rules. The one allowed exception is **response field visibility by
  seat role**: a seat route whose answer differs per role (today `GET /v1/api/investigations/{id}`) passes the seat's role
  (`authenticatedParticipant().role`) to its operation's mapper, which leaves out the fields that role may not see. The
  application layer still returns only what some role may see (every hint of the current stage with its `revealed` flag, narrowed by the mapper to the revealed ones for a detective, who does not get the revealed solution of the last stage either; never an unrevealed solution, the culprit, the
  display code or the owner); the one exception is `GET /v1/api/investigations/{id}/culprit`, an all-roles seat route
  that returns the culprit and the walkthrough once the investigation is finished (`Investigation.requireFinished()`).
  The mapper only narrows it per role (the `attemptsLeft` of an `accusation.failed` event is narrowed the same way in the
  events response mapper), and the controller test of that operation has a strict payload per role. Errors are handled by one
  `<Model>ExceptionHandler` per sealed exception plus one `GlobalExceptionHandler`
  (see `error-handling.md`).
  **Layout:** every operation has its own package under `rest`, named for the operation like its use case
  (`rest/create/`, `rest/record/`, `rest/search/`), holding its controller, its mapper and any code only that
  operation uses (for example an SSE feed). The module's `<Model>ExceptionHandler` and mappers shared by several
  operations sit directly in `rest/`. An operation package never imports another operation package; move shared code up to `rest/`.
- `database`: Spring Data MongoDB, three pieces per aggregate: a `Jpa<Aggregate>` `@Document` class
  (a **persistence model, separate from the domain object**) whose file also holds the `toDocument()`/`toDomain()`
  extension functions (no mapper class), a `Jpa<Aggregate>Repository` interface extending
  `CoroutineCrudRepository`, and a `Mongo<Aggregate>Repository` adapter that implements the port by delegating
  to that interface and **lets every exception bubble up** (no catching, no domain exceptions;
  see the `mongo-persistence` skill). The `Jpa` prefix is only a name:
  there is no JPA/Hibernate. Never annotate domain classes for Mongo or Jackson, and never expose the Spring
  Data interface or the documents outside `database`.
- `client`: outbound adapters over `WebClient`, with timeouts, mapping external DTOs to domain
  concepts at the boundary. External models never leak inward.
- `config`: one `@Configuration` class per module named `<Module>Dependencies` (`UserDependencies`,
  `SharedDependencies`) that declares **every bean of that module**: the port adapters (for example
  `MongoUserRepository(jpaUserRepository)`, returned as the port type) and the command/query handlers (built from
  the ports). Adapters carry no `@Component`; this class is the only place `@Bean` appears. One exception in `shared/config`:
  `ObservabilityDependencies` declares the `<Area>Observability` classes apart from `SharedDependencies`, because the `@DataMongoTest`
  slice of the adapter tests imports `SharedDependencies` and has no `MeterRegistry`; do not fold it back.
```kotlin
@Configuration
class UserDependencies {
    @Bean
    fun userRepository(repository: JpaUserRepository): UserRepository = MongoUserRepository(repository)

    @Bean
    fun confirmUserCommandHandler(repository: UserRepository) = ConfirmUserCommandHandler(repository)
}
```
- Constructor injection only. No field injection, no `@Autowired` on fields.

## Cross-context rules

- Contexts talk through application-level ports or domain events, never through each other's
  `domain` or `infrastructure` packages.
- **Modules of the same context** (for example `investigation.investigation`, `investigation.members`, `investigation.events`)
  may use each other's **driven ports in their `application` layer**, mainly the sibling's repository
  (`InvestigationRepository`, with its criteria) and its other ports such as `InviteCodeSigner`, plus the shared value
  objects those ports use. Do not add a gateway or anti-corruption adapter between sibling modules. This does not extend
  to a sibling's aggregates' behavior, `infrastructure`, or another context: sibling `application` code may read what the
  port returns and call a read-only behavior of the returned aggregate (one that changes no state, such as `Case.characterDocument(id)`), but state changes to a sibling's aggregate stay in that module's own use cases. A module's `domain`
  never imports a sibling module.
- **Changing a sibling module's state** goes through that module's **command handler**: the use case receives the
  sibling's `<Verb><Noun>CommandHandler` and calls `handle(...)` with a sibling command (for example the abandon use case
  calls `RecordInvestigationEventsCommandHandler` with `RecordInvestigationCanceled`). Never rebuild the sibling's use case
  from its ports, and never call a sibling's use case class directly. The command carries raw input, so the sibling
  keeps its own validation and exceptions. Query handlers of a sibling may be used the same way for reads. Use this
  only between modules of the same context; across contexts keep using application-level ports or domain events.
- Shared kernel in `shared` stays tiny: ids/base types, error contracts, observability, security, and the cross-cutting
  driven ports every module needs (`Clock`, `IdGenerator`, `TransactionRunner`), plus the `<Area>Observability` metric classes.
- **Custom metrics** live in the shared kernel, in `shared/observability`, one concrete class per area
  (`CaseObservability`, `InvestigationObservability`) extending the abstract `MetricRecorder` (holds the `MeterRegistry`,
  protected `incrementCounter(metric, tags)`). There is **no port and no Fake** for them, by the user's choice: use cases and
  handlers take the class itself, it is the one Micrometer-backed type application code may depend on, and its bean is
  declared in `ObservabilityDependencies`.
  - One public `record<Event>(...)` function per metric, whose parameters are the attributes the metric carries (shared
    value objects such as `InvestigationId`, `UserId`, `CaseReference`, `StageId`, plus plain values such as a timestamp
    or a count), so dashboards and alerts can filter on them.
  - Each metric name is a `const val` in the class's private companion (`mystery.<plural resource>.<event>`, dotted, the
    event in kebab case, for example `mystery.investigations.hint-used`), as are the tag keys (kebab case,
    `investigation-id`, `case-reference`).
  - A new metric is one function and one constant; a new area is a new class and a new bean. A new meter type (timer,
    gauge) gets its protected helper on `MetricRecorder` with its first production caller.
  - The use case records **after** `inTransaction { ... }` returns, and only when something changed (an idempotent no-op
    records nothing).
  - Tags may hold ids and timestamps because the user wants them as attributes. Every distinct tag combination is a new
    time series kept in memory until restart and exported on every step, so a new id or timestamp attribute is a
    deliberate decision, never a default.
  - Application tests build the real class over a `SimpleMeterRegistry` through `RecordedMetrics` (`src/test`,
    `shared/observability`) and assert with `assertRecorded(metric, tags)`, `assertNotRecorded(metric)` and
    `assertNothingRecorded()`.
- **Atomic multi-write use cases** (several writes that must commit together, such as a producer's own writes plus the
  events it records) run inside `TransactionRunner.inTransaction { ... }`, never `@Transactional` (no Spring in
  `application`; a use case built with `X(dependencies)` is not a bean, so the annotation would be ignored). The runner
  joins a transaction that is already active, so nested use cases need no extra code. Record events as the last write.

## Smell checklist (reject in review)

- Anemic domain: aggregates are bags of getters/setters and the use case holds the rules.
- Framework annotation or type in `domain` or `application`.
- A module reaching into a sibling's `domain` (outside its ports and shared value objects) or `infrastructure`, a sibling's
  domain importing a module, or a use case changing a sibling's aggregate instead of calling that module.
- A port interface placed in `application` (ports always go in the `domain` package).
- A use case, command or handler placed outside its own `application/<use-case>/` package.
- A port named after its technology (`MongoUserRepository` in `domain`).
- A port function no use case calls.
- A repository port method named anything but `save`/`find`/`search`/`delete`/`exists`; `save` returning a value or taking loose
  value objects/primitives instead of the aggregate; `find`/`search`/`delete`/`exists` without their own sealed criteria, or sharing one criteria type.
- A `find` used only to test presence (`find(...) == null`), where `exists` fits.
- A public value-object constructor, or validation outside `createOrElse`.
- An enum plus nullable fields, or boolean flags, where a sealed type would model the variants.
- A `when` over a sealed type with an `else` branch.
- A use case calling another module's use case class directly instead of that module's command handler, a shared
  domain service or a port.
- A controller (or anything else) depending on a use case instead of the handler, or a controller injecting anything but its handler (except `IdTokenProfileExtractor`); a handler that receives a use case,
  mapper or domain service instead of ports (a sibling module's command or query handler is allowed), or that holds rules; a use case receiving raw strings/numbers.
- `@Component`, `@Service`, `@Repository` or `@Bean` on a use case, mapper, domain service or adapter, or `@Bean`
  outside a `<Module>Dependencies` class.
- Persistence document returned from a use case or controller, or a use case/controller depending on a Spring Data repository instead of the port.
- `jakarta.persistence`, Hibernate, `@Entity` or `JpaRepository` anywhere: persistence is Spring Data MongoDB only.
- Exception message returned to the client; business failure thrown as anything but the model's sealed exception.
- A hand-written API request/response DTO, or a controller that does not implement a generated interface.
- A new endpoint or error code without the matching `openapi.yaml` change.
- An `infrastructure` package named `web` or `persistence` (or a shared one), or any non-technical name: use `rest`,
  `database`, `client`, `config` (and `generator` for the adapters of code-generation ports, `caserules` for the adapters
  that answer `investigation`'s `CaseRules` port and `phone`'s `PhoneAudio` port by calling the `cases` query handler).
- Any import of `mystery.game.backend.investigation` from `mystery.game.backend.cases`: the dependency runs only
  `investigation` -> `cases`, through application-level handlers.
- A public function, property or class in `src/main` whose only callers are tests (check each behavior added to an
  aggregate or value object with a search for its callers outside `src/test`, `src/integrationTest` and `src/e2eTest`).
- A controller outside `infrastructure/rest/<operation>/`, two controllers in one operation package, an exception handler
  outside `rest/`, or an operation package importing another operation package.
- A `Jpa*` or `Mongo*` class outside `infrastructure/database` (or `shared/database`).
- A test package that does not mirror the package of the code it tests.
- OpenAPI documentation annotations (`@Operation`, `@Schema`, `@ApiResponse`) on controllers or DTOs: the spec, not the code, documents the API.
- Removing the catch-all `anyExchange().authenticated()` from `SecurityConfiguration`, or permitting more than the docs paths, the public registration endpoints guarded by their own code
  (`POST /v1/api/investigations/members/display` and `POST /v1/api/investigations/members/detective`).
- A second credential on a path that is not in `SEAT_ROUTES`, or a second `SecurityWebFilterChain` other than the members module's participant chain: that chain matches each route of `SEAT_ROUTES` with its own HTTP method (`SeatRoute.method`, `GET` by default; `POST .../intro/finish` is the only other one) on the routes of `SEAT_ROUTES` (`.../investigations/{id}`, `.../investigations/{id}/events`, `.../investigations/{id}/phone`, `.../investigations/{id}/evidences`, `.../investigations/{id}/board`, `.../investigations/{id}/members`, `.../investigations/{id}/intro`, `.../investigations/{id}/intro/finish`, `.../investigations/{id}/culprit`, `/v1/api/cases/{caseId}/characters`), takes the investigation from the path variable or, for routes outside an investigation, from the `investigationId` query parameter, reads the required `seat` query parameter (`lead`, `display` or `detective`), authenticates only the `part-<investigationId>-<seat>` cookie (never the `Authorization` header; a token whose member has another role than `seat` is rejected) and takes the role, case and owner from the stored member and investigation, never from the request. A seat route must be declared with `cookieAuth` in `openapi.yaml` (`OpenApiSeatRoutesTest` fails on drift), its roles are `SeatRoute.roles` (every role by default, only the display and the lead for `board`, `members` and `intro/finish`, only the display for `intro`, mirrored by `x-seat-roles` and checked by `OpenApiSeatRoutesTest`; a seat of another role is answered `403`), and its controller reads `authenticatedParticipant()`; a path-id or query-id that differs from the seat is never trusted.
  Every other path uses the Bearer chain in `SecurityConfiguration`.
- A Bearer operation that needs a scope but has no `ScopeRules` entry plus `x-required-scopes` and a `403` response in `openapi.yaml`, or a scope read from the `scope` claim instead of `permissions` (`OpenApiScopesTest` fails on drift).
- A raw member token anywhere but the cookie: it is stored only as its SHA-256 hash, never returned in a body, logged or put in `toString`.
- A path in `openapi.yaml` that does not start with `/v{n}/api/`, or that has a verb anywhere but as its last segment, or an access keyword
  (`public`, `internal`, `admin`, `private`), or a hard-coded `/api/` path in `SecurityConfiguration` instead of its `API_PREFIX` (`.claude/rules/api-urls.md`).
- `try/catch`, `runCatching` or `ResponseEntity<*>`/`ResponseEntity<Any>` in a controller.
- An `<Model>ExceptionHandler` missing a subclass, using `else`, or lacking highest precedence over the global handler.
- Stdlib `runCatching` or `catch (Throwable/Exception)` in suspend code.
- Main code importing Micrometer (`io.micrometer.*`) outside `shared/observability` or `shared/config`, a metric recorded inside a transaction block, a metric name or tag key written outside its observability class, or a tag holding free text.
