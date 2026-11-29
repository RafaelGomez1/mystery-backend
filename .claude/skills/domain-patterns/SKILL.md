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

// behavior lives on the aggregate and the transitions are explicit
fun solve(by: PlayerId, at: Instant): Case = when (status) {
    CaseStatus.Open -> copy(status = CaseStatus.Solved(by, at)).also { it.record(CaseSolved(id, by, at)) }
    is CaseStatus.Solved -> throw CaseAlreadySolved(id)
    is CaseStatus.Abandoned -> throw CaseAbandoned(id)
}   // exhaustive when, no else
```

## Minimal ports
Before adding a function to a port, answer: which use case needs it today? Can existing functions
express it? Is it named for domain intent with domain types? Does every dependent use case need it?
```kotlin
// good: exactly what use cases need, one criteria object instead of findByX family
interface CaseRepository {
    suspend fun save(case: Case)
    suspend fun findById(id: CaseId): Case?
    suspend fun find(criteria: CaseCriteria): List<Case>
}

// split by role when a use case needs only part of it
interface CaseReader { suspend fun findById(id: CaseId): Case? }
interface CaseWriter { suspend fun save(case: Case) }
```
Every new port also needs a Fake and a contract test (see `testing-with-fakes`).
