---
name: model-domain
description: Read-only DDD modeling of a feature (bounded context, aggregates, value objects, invariants, events, use cases, driven ports, Fakes). Use when behavior or business rules are being designed, before implementation.
argument-hint: <feature or behavior>
---

Model: $ARGUMENTS

Read-only: design, never edit files or write code.

Read `CLAUDE.md`, `.claude/rules/architecture.md`, `.claude/rules/error-handling.md`, the `domain-patterns` skill and the
existing code of the affected context first. Reuse the ubiquitous language already present in the code.

Produce, in this order, and keep it short:

1. **Context and language**: the bounded context and the terms used (flag any term you invented).
2. **Aggregates and invariants**: root, members, and each invariant as a testable sentence. Justify the boundary
   (what must be consistent in one transaction, what can be eventual).
3. **Value objects**: ids and concepts, each created through `createOrElse` with its validation rule and the exception it throws.
4. **State and choices**: for every status, outcome or multi-variant concept, the sealed type with one subtype per variant
   and the data each carries. Reject enum-plus-nullable-fields designs.
5. **Behaviors and domain events**: aggregate methods, the event each emits, and for each rule violation the subclass of
   the model's sealed `<Model>Exception` and the `<Model>ErrorCode`, HTTP status and operations that document it in `openapi.yaml`.
6. **Use cases**: for each, its `application/<use-case>/` package: the command/query (raw fields), the handler (ports it
   takes, value objects it builds and the exception for each invalid one), the use case (value objects in), result type,
   and the sequence (load, behavior, save, publish).
7. **Driven ports**: signatures in domain language, and for each function the use case that needs it and why existing
   functions cannot express it. Repositories use only `save`/`find`/`search`/`delete`/`exists` with their own sealed
   criteria (`.claude/rules/architecture.md`); prefer `exists` when only presence matters. Include `Clock`/`IdGenerator` if needed.
8. **Fakes needed** for each new port (repositories implement `FakeRepository`; other Fakes ship assertion functions).
9. **Open questions** that change the model. Ask, do not guess.

Never design anemic aggregates, never reference another aggregate by object, never name technology in a port.
State what you verified in the code and what you inferred.
