---
name: test-mothers
description: Object mothers for tests: one per value object and per aggregate/entity, generating valid random data with Kotlin Faker. Use when adding a value object or aggregate, or when a test needs domain objects.
---

Read `.claude/rules/testing.md`.

## Rule
**Every value object and every aggregate (and every entity inside one) has an object mother.** Tests create domain
objects only through mothers, never with constructors, factories or repeated literals. Mothers live in
`src/test/kotlin/.../<context>/<module>/mother/`, named `<Type>Mother`, so `src/integrationTest` and `src/e2eTest` reuse them.
Existing: `shared/mother/ClockMother`.

## Random data: one shared `TestFaker`
Random values come from **Kotlin Faker** (`io.github.serpro69:kotlin-faker`, a `testImplementation` dependency).
```kotlin
// src/test/kotlin/.../shared/mother/TestFaker.kt
object TestFaker {
    val faker = Faker()
}
```
**Never call `faker.random.nextLong(LongRange)` with a wide range** (for example epoch milliseconds): in 2.0.0-rc.13 it
iterates every element of the range (`minOrNull`/`maxOrNull`) and the test hangs. Use `nextLong(from, until)` instead.
Pinned to `2.0.0-rc.13` (the latest, a release candidate). Verify on first use its provider API
(`faker.name`, `faker.internet`, ...): the snippets here use the 1.x style and are unchecked against 2.x.

## Value-object mother
`random()` gives a valid instance; `of(raw)` builds a specific one. Both go through the real `createOrElse`, so an
invalid mother or a changed rule fails loudly with a clear message.
```kotlin
object EmailMother {
    fun random(): Email = of(TestFaker.faker.internet.email())

    fun of(raw: String): Email = Email.createOrElse(raw) { error("Invalid test email: $raw") }
}

object UserIdMother {
    fun random(): UserId = of(UUID.randomUUID().toString())

    fun of(raw: String): UserId = UserId.createOrElse(raw) { error("Invalid test user id: $raw") }
}
```
Sealed value objects get one function per variant (`StatusMother.pending()`, `StatusMother.confirmed()`) plus
`random()` that picks one of them.

## Aggregate mother
`random()` takes **every field as a parameter with a random default**, so a test overrides only what it asserts on.
Named factories cover each state of a sealed type. Build through the real domain factory (`create` for a new
aggregate, `restore` for a stored one), never through reflection or copy tricks.
```kotlin
object UserMother {
    fun random(
        id: UserId = UserIdMother.random(),
        name: UserName = UserNameMother.random(),
        email: Email = EmailMother.random(),
        createdAt: OffsetDateTime = ClockMother.now(),
    ): User = User.restore(id, name, email, createdAt, UserStatus.Pending)

    fun confirmed(id: UserId = UserIdMother.random()): User = random(id = id).apply { confirm() }
}
```
An aggregate mother composes the mothers of its value objects.

## Using mothers in tests
- **Never assert on a specific random value.** Whatever the test asserts, it passes in explicitly or reads from the
  object it created: `val existing = UserMother.random(email = EmailMother.of("ada@example.com"))`.
- Random collisions are possible (two random names can match). When uniqueness matters, pass explicit values.
- Commands carry raw strings: take them from the mother's objects (`existing.email.value`).
- Controller-test happy paths need literal expected JSON, so build the aggregate with every field set explicitly
  (`UserMother.random(id = UserIdMother.of("6f1c0a52-..."), name = ..., ...)`), never a bare `random()`.
- A test failure must be reproducible: log or print the inputs through the assertion message, not the seed.

## Checklist
- A new value object or aggregate comes with its mother in the same change.
- Valid by construction, through the real factories; `random()` plus `of(raw)` for value objects; all-fields-with-random-defaults for aggregates.
- Random from `TestFaker`; tests never depend on a specific random value.
