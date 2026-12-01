---
name: mongo-persistence
description: Persistence adapters on Spring Data MongoDB (reactive, coroutines): the Jpa document with its conversion extension functions, the CoroutineCrudRepository interface, the port adapter that lets failures bubble up, and indexes. Use when adding or changing a repository implementation or a stored document.
---

> Naming: despite the `Jpa` prefix, nothing here is JPA. These are **Spring Data MongoDB** classes
> (`org.springframework.data.mongodb...`). Never add `jakarta.persistence`/Hibernate, `@Entity` or `JpaRepository`.

## The three pieces per aggregate
All in `<context>/<module>/infrastructure/persistence/`. The application layer sees only the port.

| Piece | Name | Role |
| --- | --- | --- |
| Document + conversions | `Jpa<Aggregate>` (one file) | the stored shape (`@Document`) and the extension functions `toDocument()` / `toDomain()` |
| Spring Data repository | `Jpa<Aggregate>Repository` | interface extending `CoroutineCrudRepository` |
| Adapter | `Mongo<Aggregate>Repository` | implements the port from the `domain` package, delegating to the Spring Data interface |

There is **no mapper class**: conversions are extension functions in the document's file.

### 1. Document and conversions
An immutable Kotlin data class. Fields are strings, numbers, booleans, `Instant`/`OffsetDateTime` and nested
document classes only: no domain types, no domain annotations.
```kotlin
@Document(collection = "sessions")
data class JpaSession(
    @Id val id: String,
    @Indexed(unique = true) val code: String,
    val status: String,             // sealed state is stored as a discriminator + the variant's own fields
    val solvedBy: String?,
    val solvedAt: Instant?,
    @Version val version: Long?,    // optimistic locking, when concurrent updates are possible
)

fun Session.toDocument(): JpaSession = JpaSession(/* ... */)

fun JpaSession.toDomain(): Session =
    Session.restore(                // restore, not create: no events, no creation rules
        id = SessionId.createOrElse(id) { IllegalStateException("Stored session has an invalid id: $id") },
        /* ... */
    )
```
Sealed domain types are stored as a `type`/`status` string plus the fields of the variant; `toDomain()` rebuilds the
exact subtype. Never persist `_class` of a domain type.

When `toDomain()` rebuilds value objects with `createOrElse`, the error lambda returns a **non-domain** exception
(`IllegalStateException`): stored data that violates a domain rule is a data/programming problem, not a business
failure, and it ends as a `500`. The persistence layer never throws a domain exception.

### 2. Spring Data repository (the interface that extends `CoroutineCrudRepository`)
```kotlin
interface JpaSessionRepository : CoroutineCrudRepository<JpaSession, String> {
    suspend fun findByCode(code: String): JpaSession?
    suspend fun existsByCode(code: String): Boolean
    fun findAllByStatus(status: String): Flow<JpaSession>
}
```
Declare only the queries a port function needs. Use derived queries or `@Query`; for anything more complex inject
`ReactiveMongoTemplate` into the adapter. Never expose this interface or `JpaSession` outside `persistence`.

### 3. Adapter: no error handling
No `@Component`: the adapter is a plain class, declared as a `@Bean` (returning the port type) in the module's
`<Module>Dependencies` (see `architecture.md`):
`@Bean fun sessionRepository(repository: JpaSessionRepository): SessionRepository = MongoSessionRepository(repository)`.
```kotlin
class MongoSessionRepository(
    private val repository: JpaSessionRepository,
) : SessionRepository {

    override suspend fun save(session: Session) {
        repository.save(session.toDocument())
    }

    override suspend fun find(criteria: FindSessionCriteria): Session? =
        when (criteria) {
            is FindSessionCriteria.ById -> repository.findById(criteria.id.value)
            is FindSessionCriteria.ByCode -> repository.findByCode(criteria.code.value)
        }?.toDomain()

    override suspend fun search(criteria: SearchSessionsCriteria): List<Session> =
        when (criteria) {
            is SearchSessionsCriteria.ByStatus -> repository.findAllByStatus(criteria.status.name).toList()
        }.map { it.toDomain() }

    override suspend fun exists(criteria: ExistsSessionCriteria): Boolean =
        when (criteria) {
            is ExistsSessionCriteria.ByCode -> repository.existsByCode(criteria.code.value)
        }

    override suspend fun delete(criteria: DeleteSessionCriteria) {
        when (criteria) {
            is DeleteSessionCriteria.ById -> repository.deleteById(criteria.id.value)
        }
    }
}
```

## Errors: let everything bubble up
- **Database adapters never throw domain exceptions and never catch or translate anything.** Whatever the driver or
  Spring Data throws (`DuplicateKeyException`, optimistic locking failure, timeouts, connection errors) propagates
  unchanged to `GlobalExceptionHandler`, which answers `500` "Unexpected error" and logs the cause. No `try/catch`.
- Business rules that depend on stored state are enforced **before** saving, in the use case and domain: for example
  check uniqueness with a port query and throw the model's sealed exception there. The unique index is only a safety
  net. Consequence to accept: two concurrent requests that both pass the check will make the second save fail with a `500`,
  not a `409`.
- This follows `.claude/rules/error-handling.md`.

## Rules
- The port has only `save(aggregate)`, `find(criteria): T?`, `search(criteria): List<T>`, `delete(criteria)` and
  `exists(criteria): Boolean` (see `architecture.md`); the adapter turns each criteria variant into a Spring Data call
  with an exhaustive `when`. `exists` maps to a derived `existsBy...` query, never to a fetch. The Spring Data
  interface keeps its own method names (`findByCode`, `existsByCode`, ...); the naming rule applies to the port.
- Idempotent writes: save by id (upsert); do not rely on catching duplicates. A repository `save` is a plain upsert. When
  overwriting would be a bug (an append-only log), the **use case** guards it before saving (`exists`, then a sealed
  exception); the unique index is only a safety net.
- **Counters and other non-repository ports** (for example a per-aggregate sequence allocator) are ports of their own,
  with an adapter that uses `ReactiveMongoTemplate` (`findAndModify` with `$inc`, `upsert`, `returnNew`) and a small
  `@Document` for the counter. They are never exposed through a repository and never cleaned up by a TTL.
- **Transactions**: writes that must commit together run through the shared `TransactionRunner` (see
  `architecture.md`). Mongo transactions need a **replica set** (Atlas is one; the Testcontainers 2.x `MongoDBContainer` is
  standalone unless you call `.withReplicaSet()`, which `TestcontainersConfiguration` does) and cannot build indexes, so indexes are built at startup. Two transactions writing one
  document conflict; the runner retries a bounded number of times on `TransientTransactionError`.
- Indexes: declare with `@Indexed`/`@CompoundIndex`. Index auto-creation may be off by default in Spring Data MongoDB, so
  enable `spring.data.mongodb.auto-index-creation` (or create indexes explicitly), and prove in the integration test, by
  behavior through the port, that each unique index really rejects a duplicate save (never by inspecting index metadata).
  Creation is asynchronous, and a failed build is only logged, so the repository test imports the shared test support
  `MongoIndexesConfiguration` (builds every index before any test runs). Never wait for an index by saving duplicates:
  they make the unique index impossible to build.
- Store times as UTC instants.

## Testing
Test the adapter through its port against a real MongoDB with Testcontainers (see `adapter-testing`): save and read
back (including saving an existing aggregate again), every `find`, `search`, `exists` and `delete` criteria, plus the
document shape and the `toDocument()`/`toDomain()` round trip. The test uses the port; the Spring Data repository only
for corrupt documents and stored-shape reads, and only for facts no port function (`find`, `search`, `exists`) can
observe; never `ReactiveMongoTemplate`. Indexes are proven by behavior (a duplicate
save on a unique index throws the driver's exception, unchanged and not wrapped in a domain exception; a sparse key
does not block), not by inspecting index metadata.
