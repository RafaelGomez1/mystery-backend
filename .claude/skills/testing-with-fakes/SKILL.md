---
name: testing-with-fakes
description: How to write Fakes with built-in assertion functions, contract tests and application behavior tests without Mockito/MockK. Use when adding or changing a port, use case, or any unit/application test.
---

Read `.claude/rules/testing.md`. Core recipe:

**Fake for a port, with its own assertion functions**
```kotlin
class InMemoryUserRepository : UserRepository {
    private val store = linkedMapOf<UserId, User>()
    private var failure: Throwable? = null

    override suspend fun save(user: User) { failure?.let { failure = null; throw it }; store[user.id] = user }
    override suspend fun findById(id: UserId): User? = store[id]

    fun failNextSaveWith(error: Throwable) { failure = error }

    // assertion functions: outcome-based, readable failure messages
    fun assertSaved(id: UserId) =
        assertTrue(id in store, "Expected user $id to be saved, but saved were: ${store.keys}")
    fun assertNothingSaved() =
        assertTrue(store.isEmpty(), "Expected nothing saved, but saved were: ${store.keys}")
}

class RecordingEventPublisher : DomainEventPublisher {
    private val published = mutableListOf<DomainEvent>()
    override suspend fun publish(event: DomainEvent) { published += event }

    fun assertPublished(vararg expected: DomainEvent) =
        assertEquals(expected.toList(), published, "Published events differ")
    fun assertNothingPublished() = assertTrue(published.isEmpty(), "Unexpected events: $published")
    fun clear() = published.clear()
}
```

**Contract test (abstract, in `src/test`), run against Fake and real adapter**
```kotlin
abstract class UserRepositoryContract {
    abstract fun repository(): UserRepository

    @Test fun `save then findById returns the same user`() = runTest {
        val user = aUser()
        repository().save(user)
        assertEquals(user, repository().findById(user.id))
    }
}
// src/test: class InMemoryUserRepositoryTest : UserRepositoryContract() { ... }
// src/integrationTest: class MongoUserRepositoryIT : UserRepositoryContract() { ... Testcontainers ... }
```

**Application behavior test spanning use case + domain**
```kotlin
class CreateUserTest {
    private val app = UserTestApp()   // real use cases wired to fresh fakes

    @Test fun `creating a user persists it and publishes UserCreated`() = runTest {
        val result = app.createUser(CreateUserCommand(name = "Ada", email = "ada@example.com"))

        app.users.assertSaved(result.id)
        app.events.assertPublished(UserCreated(result.id))
    }

    @Test fun `creating a user with a taken email is rejected and nothing is published`() = runTest {
        app.createUser(CreateUserCommand("Ada", "ada@example.com"))
        app.events.clear()

        assertFailsWith<EmailAlreadyTaken> { app.createUser(CreateUserCommand("Bob", "ada@example.com")) }
        app.events.assertNothingPublished()
    }
}
```

Checklist: fakes deterministic (queue-style `FakeClock.willReturn(...)`, `FakeIdGenerator.generateIds(...)`), assert through the fake's
assertion functions (outcomes, not interactions), every business rejection covered with the exact
sealed-exception subclass, events asserted, `runTest` for suspend code, test mothers from
`<context>/mother`, no Spring context.
