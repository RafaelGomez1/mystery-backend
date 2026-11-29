---
paths:
  - "src/main/**"
---

# DDD and hexagonal architecture rules

## Dependency direction

`infrastructure -> application -> domain`. Never the reverse. Adapters implement ports that
live in `application/port`; the application layer never names an adapter.

## Domain layer (`<context>/domain`)

- Pure Kotlin. No framework imports, no `suspend`, no I/O, no `Clock.now()`/`UUID.randomUUID()`
  calls: time and ids arrive as parameters (provided by application through ports).
- **Value objects** for every id and domain concept: `@JvmInline value class UserId(val value: String)`
  or `data class`. Validate in `init`/factory and throw a domain exception. No raw
  `String`/`UUID`/`Int` for domain concepts in signatures.
- **Aggregates** are the consistency boundary. One repository per aggregate root. Reference other
  aggregates by id, never by object. Mutate only through intention-revealing methods
  (`accuse(...)`, not `setStatus(...)`). Keep constructors private and use factories
  (`create(...)` for new, `restore(...)` for rehydration with no events).
- **Domain events** are created inside the aggregate (`create`/behavior methods), collected in the
  aggregate and drained by the use case after the aggregate is saved.
- **Domain services** only for rules that do not belong to a single aggregate. Stateless, pure.
- **Exceptions**: one `sealed` `<Context>Exception` hierarchy per context in `domain/exception`.
  Technical message in the exception, no HTTP types, no client-facing text.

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
- Repository naming: `save`, `findById`, `findAll`/`findPaginated`, `delete`. Return the domain type,
  `T?` for optional, `List`/`Page` for collections. Absence is `null` or a domain exception raised in
  the use case, never a framework exception.

## Infrastructure layer (`<context>/infrastructure`)

- `web`: WebFlux controllers (one per operation: `Create*Controller`, `Get*Controller`),
  request/response DTOs, mappers to commands/queries. Validate request shape here.
  Map domain exceptions in one `@Component` `<Context>ExceptionHandler` and delegate from a
  `GlobalExceptionHandler`. No business rules, no `try/catch`.
- `persistence`: Mongo `@Document` classes are **persistence models, separate from domain objects**,
  with explicit mappers. Never annotate domain classes for Mongo or Jackson.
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
- A use case calling another use case instead of sharing a domain service or a port.
- Persistence document returned from a use case or controller.
- Exception message returned to the client.
