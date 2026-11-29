---
name: testing-with-fakes
description: How to write Fakes, contract tests and application behavior tests without Mockito/MockK. Use when adding or changing a port, use case, or any unit/application test.
---

Read `.claude/rules/testing.md`. Core recipe:

**Fake for a port**
```kotlin
class InMemoryUserRepository : UserRepository {
    private val store = linkedMapOf<UserId, User>()
    private var failure: Throwable? = null

    override suspend fun save(user: User) { failure?.let { failure = null; throw it }; store[user.id] = user }
    override suspend fun findById(id: UserId): User? = store[id]

    fun all(): List<User> = store.values.toList()
    fun failNextSaveWith(error: Throwable) { failure = error }
}
```

**Contract test (testFixtures), run against Fake and real adapter**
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

        assertEquals(result.id, app.users.all().single().id)
        assertEquals(listOf(UserCreated(result.id)), app.events.published)
    }

    @Test fun `creating a user with a taken email is rejected`() = runTest {
        app.createUser(CreateUserCommand("Ada", "ada@example.com"))
        assertFailsWith<EmailAlreadyTaken> { app.createUser(CreateUserCommand("Bob", "ada@example.com")) }
    }
}
```

Checklist: fakes deterministic (`FakeClock`, `SequentialIdGenerator`), outcomes asserted not
interactions, every rejection covered, events asserted, `runTest` for suspend code, test
mothers from testFixtures, no Spring context.
