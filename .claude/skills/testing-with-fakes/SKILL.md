---
name: testing-with-fakes
description: How to write repository Fakes on the FakeRepository interface, other Fakes and application behavior tests without Mockito/MockK. Use when adding or changing a port, use case, or any unit/application test.
---

Read `.claude/rules/testing.md`. Fakes live in `src/test/kotlin/.../<context>/<module>/fakes/`; the shared base
is `shared/fakes/FakeRepository.kt` (read it before writing a fake).

## Which kind of fake

| Port | Fake | Base |
| --- | --- | --- |
| Aggregate repository | `Fake<Aggregate>Repository` | implements the port **and** `FakeRepository<ID, T>` |
| Clock, id generator | `FakeClock`, `FakeIdGenerator` (exist) | queue-style: declare values first with `willReturn(...)` / `generateIds(...)` |
| Event publisher, notification sender, outbound gateway | `Fake<Port>` | standalone: records calls, ships its own assertion functions |

## `FakeRepository<ID, T>`

Declares the stores and gives every repository fake the same behavior:

| Member | Meaning |
| --- | --- |
| `elements: MutableMap<ID, T>` | the stored aggregates, keyed by the aggregate id (or other natural key) |
| `errors: MutableList<Throwable>` | queued failures |
| `willFailWith { ... }` | wrap **every** port function body: throws the oldest queued error, otherwise runs the block |
| `shouldFailWith(error)` | queue a failure: the next guarded call throws it (FIFO, one per call) |
| `elements.saveOrUpdate(value, id)` | insert or replace |
| `assertContains(vararg T)`, `assertDoesNotContain(vararg T)` | assert on stored values |
| `assertContainsId(vararg ID)`, `assertDoesNotContainId(vararg ID)` | assert on stored keys |
| `assertEmpty()` | nothing stored |
| `resetFake()` | clear elements and errors (only for a fake shared across tests) |

Watch out: `assertContains`/`assertContainsId` use kotest `shouldContainAnyOf`, so with several arguments they
pass when **any one** is present. Assert one element per call when you mean "this one is there".

## Repository fake template
Wrap each port function in `willFailWith`. The lambda is not `suspend`, which is fine because a fake only
touches the in-memory map; never call another suspend function inside it.
```kotlin
class FakeUserRepository :
    UserRepository,
    FakeRepository<UserId, User> {
    override val elements = mutableMapOf<UserId, User>()
    override val errors = mutableListOf<Throwable>()

    override suspend fun save(user: User) {
        willFailWith { elements.saveOrUpdate(user, user.id) }
    }

    // a repository port has only save / find / search / delete / exists; each of the last four takes its own sealed criteria
    // and the fake handles every variant with an exhaustive `when` (`exists` returns a Boolean, e.g. `elements.values.any { ... }`)
    override suspend fun find(criteria: FindUserCriteria): User? =
        willFailWith {
            when (criteria) {
                is FindUserCriteria.ById -> elements[criteria.id]
                is FindUserCriteria.ByEmail -> elements.values.find { it.email == criteria.email }
            }
        }

    override suspend fun search(criteria: SearchUsersCriteria): List<User> =
        willFailWith {
            when (criteria) {
                is SearchUsersCriteria.ByName -> elements.values.filter { it.name == criteria.name }
            }
        }

    override suspend fun delete(criteria: DeleteUserCriteria) {
        willFailWith {
            when (criteria) {
                is DeleteUserCriteria.ById -> elements.remove(criteria.id)
            }
        }
    }
}
```
A fake must behave like the real adapter (same ordering, same "not found" result, same overwrite
semantics); the adapter integration tests exercise the real one.

## Recording fake (non-repository), with its own assertions
```kotlin
class FakeDomainEventPublisher : DomainEventPublisher {
    private val published = mutableListOf<DomainEvent>()

    override suspend fun publish(event: DomainEvent) { published += event }

    fun assertPublished(vararg expected: DomainEvent) =
        assertEquals(expected.toList(), published, "Published events differ")
    fun assertNothingPublished() = assertTrue(published.isEmpty(), "Unexpected events: $published")
    fun resetFake() = published.clear()
}
```

## Application behavior test spanning handler + use case + domain: required class structure
Every test class of a use case has exactly this shape, with no shared fixture or base class:

1. One `private val` per port, named after the port (`userRepository`, `clock`, `publisher`), each a **fake**.
2. The command/query **handler** (the SUT, the use case's public API) built directly from those fakes, in the same
   order as its constructor. Everything below it (the use case the handler builds itself, aggregates, value objects,
   domain services) is the **real** code, never a fake. Drive it with raw commands, as a controller would.
3. A `@BeforeEach fun setUp()` that resets **every** fake (`resetFake()`).
4. Tests after that.

```kotlin
class CreateUserTest {
    private val userRepository = FakeUserRepository()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val publisher = FakeDomainEventPublisher()

    private val handler =
        CreateUserCommandHandler(
            userRepository,
            idGenerator,
            clock,
            publisher,
        )

    @BeforeEach
    fun setUp() {
        userRepository.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        publisher.resetFake()
    }

    @Test fun `creating a user persists it and publishes UserCreated`() = runTest {
        idGenerator.generateIds("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
        clock.willReturn("2026-11-29T10:00:00Z")

        val result = handler.handle(CreateUserCommand(name = "Ada", email = "ada@example.com"))

        userRepository.assertContainsId(result.id)
        publisher.assertPublished(UserCreated(result.id))
    }

    @Test fun `creating a user with a taken email is rejected and nothing is published`() = runTest {
        val existing = UserMother.random()                        // test mother: valid random aggregate
        userRepository.elements[existing.id] = existing           // given: arrange through the fake's store

        assertFailsWith<EmailAlreadyTaken> { handler.handle(CreateUserCommand("Bob", existing.email.value)) }
        publisher.assertNothingPublished()
    }

    @Test fun `an invalid email is rejected before anything is saved`() = runTest {
        assertFailsWith<InvalidEmail> { handler.handle(CreateUserCommand("Ada", "not-an-email")) }
        userRepository.assertEmpty()
    }

    @Test fun `a repository failure propagates and nothing is published`() = runTest {
        userRepository.shouldFailWith(IllegalStateException("database down"))

        assertFailsWith<IllegalStateException> { handler.handle(CreateUserCommand("Ada", "ada@example.com")) }
        userRepository.assertEmpty()
        publisher.assertNothingPublished()
    }
}
```
Notes:
- Keep the `@BeforeEach` reset even though JUnit 5 creates a new test instance per method by default:
  it keeps the class correct if the lifecycle or a shared fake ever changes. All fakes expose
  `resetFake()` (`FakeRepository` provides it; write it on standalone fakes too).
- The handler builds its use case and domain services from the ports itself, so the test only constructs the handler.
- Create domain objects with mothers (`test-mothers` skill), never with constructors or repeated literals.
- Arrange state through the fake (`elements`, or by calling the real use case that creates it), not by
  stubbing behavior.

## Checklist
- Test class shape: private fakes per port, the command/query handler constructed from them, `@BeforeEach` resetting every fake, then tests.
- Repository fakes implement the port and `FakeRepository<ID, T>`; every port function body is wrapped in `willFailWith`.
- Assert through the fake's assertion functions (outcomes), never call counts or interactions.
- Failures via `shouldFailWith(...)`, one queued error per guarded call.
- Deterministic time and ids (`FakeClock.willReturn(...)`, `FakeIdGenerator.generateIds(...)`); an undeclared call fails loudly.
- Every business rejection asserts the exact subclass of the model's sealed exception.
- Test mothers from `<context>/<module>/mother`, `runTest` for suspend code, no Spring context.
- Reuse existing Fakes and mothers (`shared/fakes`, `shared/mother`, the module's own) before writing new ones.
- Cases per use case: happy path, every business-rule rejection, idempotency, emitted events, failure paths through fake hooks.
