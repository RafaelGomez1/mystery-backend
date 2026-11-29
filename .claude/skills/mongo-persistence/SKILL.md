---
name: mongo-persistence
description: Reactive MongoDB persistence adapters: documents, mappers, repository adapters, indexes. Use when adding or changing a repository implementation or a stored document.
---

- The adapter implements a port from `application/port` and lives in `<context>/infrastructure/persistence`.
- `@Document` classes (`<Aggregate>Document`) are persistence models, separate from the domain
  aggregate, with explicit `toDomain()` / `toDocument()` mappers. Use the aggregate's
  `restore(...)` factory to rehydrate: it must not emit events or re-run creation rules.
- Prefer `ReactiveMongoTemplate`/`ReactiveMongoRepository` wrapped by the adapter; expose
  `suspend` functions to the application layer (`awaitSingleOrNull`, `awaitFirst`, `asFlow`).
- Use the domain id as `_id` where it is naturally unique; store times as UTC instants.
- Declare indexes explicitly (`@Indexed`/`@CompoundIndex` or `IndexOperations`) and test them.
  Uniqueness is enforced by an index; translate duplicate-key errors into the domain exception.
- Idempotent writes: `upsert` by id or a unique index plus handling the duplicate; never
  read-then-write without considering concurrency.
- Translate infrastructure exceptions at the adapter boundary into the application/domain
  failure types; never leak Mongo exceptions inward.
- Test via the port's contract test with Testcontainers (see `adapter-testing`).
