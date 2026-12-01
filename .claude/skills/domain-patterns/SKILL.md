---
name: domain-patterns
description: Templates for value objects (createOrElse), sealed types for state and choices, minimal driven ports, and the per-model sealed exception. Use when designing or writing domain code, value objects, aggregates or ports.
---

Rules are in `.claude/rules/architecture.md` and `.claude/rules/error-handling.md`. Templates:

## Sealed exception per model
```kotlin
sealed class UserException(message: String) : RuntimeException(message)
class InvalidEmail(value: String) : UserException("Invalid email: $value")
class EmailAlreadyTaken(email: String) : UserException("Email already taken: $email")
```

## Value object with `createOrElse`
The constructor is private. The caller supplies the error to throw, so the same value object can
be used by a use case (business error) and by persistence `toDomain()` (a non-domain `IllegalStateException` for corrupt data).
```kotlin
@JvmInline
value class Email private constructor(val value: String) {
    companion object {
        fun createOrElse(raw: String, onInvalid: () -> Throwable): Email {
            val normalized = raw.trim().lowercase()
            if (!EMAIL_REGEX.matches(normalized)) throw onInvalid()
            return Email(normalized)
        }
        private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}

// in a use case
val email = Email.createOrElse(command.email) { InvalidEmail(command.email) }
```
## Id value objects: keep them simple
Every id value object follows the same minimal shape: parse or check the raw value once, and throw `onInvalid()` on
failure. No trimming, lowercasing, normalizing or format round-trips. A UUID id wraps `UUID`:
```kotlin
@JvmInline
value class CaseId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(raw: String, onInvalid: () -> Throwable): CaseId =
            try {
                CaseId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): CaseId = CaseId(uuid)
    }
}
```
An opaque string id (a reference this context does not interpret) only rejects blank values:
`if (raw.isBlank()) throw onInvalid() else StageId(raw)`.

Use a `data class` instead of a value class when the object has more than one field; keep the
private constructor and `createOrElse`.

## Sealed types for state and multiple choices
One subtype per variant, each carrying only its own data. No enum plus nullable fields.
```kotlin
sealed interface CaseStatus {
    data object Open : CaseStatus
    data class Solved(val solvedBy: PlayerId, val at: Instant) : CaseStatus
    data class Abandoned(val reason: AbandonReason) : CaseStatus
}

fun solve(by: PlayerId, at: Instant): Case = when (status) {
    CaseStatus.Open -> copy(status = CaseStatus.Solved(by, at), events = events + CaseSolved(id, by, at))
    is CaseStatus.Solved -> throw CaseAlreadySolved(id)
    is CaseStatus.Abandoned -> throw CaseAbandoned(id)
}
```

## Immutable aggregate
All state in the primary constructor, behaviors return copies, events are constructor state. No `var`, no body properties.
```kotlin
@ConsistentCopyVisibility
data class Case private constructor(
    val id: CaseId,
    val status: CaseStatus,
    val events: List<CaseEvent>,
) {
    fun solve(by: PlayerId, at: Instant): Case = ...

    companion object {
        fun open(id: CaseId, at: Instant): Case = Case(id, CaseStatus.Open, listOf(CaseOpened(id, at)))
        fun restore(id: CaseId, status: CaseStatus): Case = Case(id, status, emptyList())
    }
}
```
The use case saves the returned aggregate, then publishes its `events`:
```kotlin
val solved = case.solve(by, clock.now())
caseRepository.save(solved)
publisher.publish(solved.events)
```
A data class with a private constructor must carry `@ConsistentCopyVisibility` so the generated `copy` is private too
(otherwise Kotlin warns now and fails to compile from language version 2.5). Callers then build instances only through
the factories and get changed instances only through the behaviors.

## Minimal ports
Before adding a function to a port, answer: which use case needs it today? Can existing functions
express it? Is it named for domain intent with domain types?
```kotlin
// repository ports: only save / find / search / delete / exists
interface CaseRepository {
    suspend fun save(case: Case)                                       // one fully built aggregate, returns nothing
    suspend fun find(criteria: FindCaseCriteria): Case?                // one or null
    suspend fun search(criteria: SearchCasesCriteria): List<Case>      // many (empty when none)
    suspend fun delete(criteria: DeleteCaseCriteria)                   // returns nothing
    suspend fun exists(criteria: ExistsCaseCriteria): Boolean          // yes/no, when the object itself is not needed
}

sealed interface ExistsCaseCriteria {
    data class ByCode(val code: CaseCode) : ExistsCaseCriteria
}

// find, search, delete and exists each have their own sealed criteria, whose variants carry value objects
sealed interface DeleteCaseCriteria {
    data class ById(val id: CaseId) : DeleteCaseCriteria
}
sealed interface FindCaseCriteria {
    data class ById(val id: CaseId) : FindCaseCriteria
    data class ByCode(val code: CaseCode) : FindCaseCriteria
}
sealed interface SearchCasesCriteria {
    data class ByInvestigator(val investigatorId: InvestigatorId) : SearchCasesCriteria
    data object Open : SearchCasesCriteria
}
```
`save` always receives the aggregate, never loose value objects: build it with the domain factory first.
```kotlin
val case = Case.open(id, code, investigatorId, at)   // the domain builds the aggregate and its events
caseRepository.save(case)                            // never save(id, code, investigatorId, ...)
```
No other repository method names (`findById`, `findAll`, `existsBy*`, `update`, `count`). Use `exists` rather than
`find(...) != null` when only presence matters.
Every new port also needs a Fake (see `testing-with-fakes`).
