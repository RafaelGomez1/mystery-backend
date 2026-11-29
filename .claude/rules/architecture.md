---
paths:
  - "src/main/**"
---

# DDD and hexagonal architecture rules

Templates for value objects, sealed state and ports are in the `domain-patterns` skill.
Error handling is in `.claude/rules/error-handling.md`.

## Dependency direction

`infrastructure -> application -> domain`. Never the reverse. Adapters implement ports that
live in `application/port`; the application layer never names an adapter.

## Domain layer (`<context>/domain`)

- Pure Kotlin. No framework imports, no `suspend`, no I/O, no `Clock.now()`/`UUID.randomUUID()`
  calls: time and ids arrive as parameters (provided by application through ports).
- **Value objects** for every id and domain concept (never raw `String`/`UUID`/`Int` in
  signatures). Constructors are private. The only way in is a `createOrElse(raw, onInvalid)`
  factory in the companion: it validates and, on failure, **throws the exception returned by the
  `onInvalid` lambda**, so the caller picks the error. See `domain-patterns`.
- **Model choices and state with sealed types.** When a concept has several variants that carry
  different data (status, outcome, result), use a `sealed interface`/`sealed class` with one
  subtype per variant holding exactly its own fields, and consume it with an exhaustive `when`
  (no `else`). Do not use an enum plus nullable fields or boolean flags.
- **Aggregates** are the consistency boundary. One repository per aggregate root. Reference other
  aggregates by id, never by object. Mutate only through intention-revealing methods
  (`accuse(...)`, not `setStatus(...)`). Keep constructors private and use factories
  (`create(...)` for new, `restore(...)` for rehydration with no events).
- **Domain events** are created inside the aggregate (`create`/behavior methods), collected in the
  aggregate and drained by the use case after the aggregate is saved.
- **Domain services** only for rules that do not belong to a single aggregate. Stateless, pure.
- **Exceptions**: one sealed `<Model>Exception` per model, thrown for every business failure.
  See `error-handling.md`.

## Application layer (`<context>/application`)

- Pure Kotlin, no Spring annotations (wiring lives in `infrastructure/config`).
- A **use case** is one class, one public `suspend operator fun invoke(command)`, named as a verb
  phrase in the ubiquitous language: `CreateUser`, `AccuseSuspect`, `FindCase`.
  It is the driving port: controllers depend on the use case class directly.
- Commands and queries are plain data classes: `<Verb><Noun>Command`, `Find<Noun>Query`.
  Return domain-agnostic results (a small result/view type or the domain object when reading),
  never framework types.
- Orchestration only: load, call domain behavior, save, publish events. **No business rules here.**
  If you are writing an `if` about the game rules, it belongs in the domain.
- **Driven ports** are interfaces in `application/port`, expressed in domain language
  (`UserRepository.save(user)`, not `insertDocument`). Include infrastructure concerns that must be
  deterministic in tests: `Clock`, `IdGenerator`, `DomainEventPublisher`.
- **Keep ports minimal.** A port function must pass all of these tests:
  1. a use case needs it today (no speculative `findAll`, `delete`, `update`);
  2. it cannot be expressed with the other functions already on the port;
  3. it is named for domain intent and returns domain types, never technology types;
  4. every use case that depends on the port needs all its functions: if a use case needs only a
     subset, split the port by role (`CaseReader`/`CaseWriter`) instead of growing one wide port.
  Prefer one function taking a small criteria/query object over a family of `findByX` functions.
- Repository naming: `save`, `findById`, `findPaginated`. Return the domain type, `T?` for optional,
  `List`/`Page` for collections. Absence is `null` or a domain exception raised in the use case,
  never a framework exception.

## Infrastructure layer (`<context>/infrastructure`)

- `web`: **OpenAPI-first.** `openapi.yaml` is the source of truth; request/response DTOs and endpoint
  interfaces are generated from it and never hand-written. WebFlux controllers (one per operation:
  `Create*Controller`, `Get*Controller`) implement the generated interfaces and map generated types
  to commands/queries with explicit mappers; generated types never enter application or domain.
  Controllers have no error handling and no business rules. Errors are handled by one
  `<Model>ExceptionHandler` per sealed exception plus one `GlobalExceptionHandler`
  (see `error-handling.md`).
- `persistence`: Spring Data MongoDB, three pieces per aggregate: a `Jpa<Aggregate>` `@Document` class
  (a **persistence model, separate from the domain object**) whose file also holds the `toDocument()`/`toDomain()`
  extension functions (no mapper class), a `Jpa<Aggregate>Repository` interface extending
  `CoroutineCrudRepository`, and a `Mongo<Aggregate>Repository` adapter that implements the port by delegating
  to that interface and **lets every exception bubble up** (no catching, no domain exceptions;
  see the `mongo-persistence` skill). The `Jpa` prefix is only a name:
  there is no JPA/Hibernate. Never annotate domain classes for Mongo or Jackson, and never expose the Spring
  Data interface or the documents outside `persistence`.
- `client`: outbound adapters over `WebClient`, with timeouts, mapping external DTOs to domain
  concepts at the boundary. External models never leak inward.
- `config`: `@Configuration` classes create use cases and wire ports to adapters.
- Constructor injection only. No field injection, no `@Autowired` on fields.

## Cross-context rules

- Contexts talk through application-level ports or domain events, never through each other's
  `domain` or `infrastructure` packages.
- Shared kernel in `shared` stays tiny: ids/base types, error contracts, observability, security.

## Smell checklist (reject in review)

- Anemic domain: aggregates are bags of getters/setters and the use case holds the rules.
- Framework annotation or type in `domain` or `application`.
- A port named after its technology (`MongoUserRepository` in `application/port`).
- A port function no use case calls, or a port that grew wide instead of being split by role.
- A public value-object constructor, or validation outside `createOrElse`.
- An enum plus nullable fields, or boolean flags, where a sealed type would model the variants.
- A `when` over a sealed type with an `else` branch.
- A use case calling another use case instead of sharing a domain service or a port.
- Persistence document returned from a use case or controller, or a use case/controller depending on a Spring Data repository instead of the port.
- `jakarta.persistence`, Hibernate, `@Entity` or `JpaRepository` anywhere: persistence is Spring Data MongoDB only.
- Exception message returned to the client; business failure thrown as anything but the model's sealed exception.
- A hand-written API request/response DTO, or a controller that does not implement a generated interface.
- A new endpoint or error code without the matching `openapi.yaml` change.
- OpenAPI documentation annotations (`@Operation`, `@Schema`, `@ApiResponse`) on controllers or DTOs: the spec, not the code, documents the API.
- Removing the catch-all `anyExchange().authenticated()` from `SecurityConfiguration`, or permitting more than the docs paths.
- `try/catch`, `runCatching` or `ResponseEntity<*>`/`ResponseEntity<Any>` in a controller.
- An `<Model>ExceptionHandler` missing a subclass, using `else`, or lacking highest precedence over the global handler.
- Stdlib `runCatching` or `catch (Throwable/Exception)` in suspend code.
