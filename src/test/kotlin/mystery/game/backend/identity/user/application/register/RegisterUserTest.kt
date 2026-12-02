package mystery.game.backend.identity.user.application.register

import kotlinx.coroutines.test.runTest
import mystery.game.backend.identity.user.application.register.RegisterUserResult.AlreadyRegistered
import mystery.game.backend.identity.user.application.register.RegisterUserResult.Registered
import mystery.game.backend.identity.user.domain.User
import mystery.game.backend.identity.user.domain.exception.InvalidUserId
import mystery.game.backend.identity.user.fakes.FakeUserRepository
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RegisterUserTest {
    private val repository = FakeUserRepository()
    private val clock = FakeClock()
    private val handler = RegisterUserCommandHandler(repository, clock)

    private val userId = UserIdMother.random()
    private val command = RegisterUserCommand(userId.value.toString())
    private val now = OffsetDateTime.parse("2026-12-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        clock.resetFake()
    }

    @Test
    fun `a user signing in for the first time is registered at the current time`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command)

            val expected = User.register(userId, now)
            assertEquals(Registered(expected), result)
            repository.assertContains(expected)
        }

    @Test
    fun `a registered user signing in again is returned unchanged`() =
        runTest {
            val registered = UserMother.random(id = userId)
            repository.save(registered)

            val result = handler.handle(command)

            assertEquals(AlreadyRegistered(registered), result)
            repository.assertCount(1)
            repository.assertContains(registered)
        }

    @Test
    fun `registering twice keeps the first registration date`() =
        runTest {
            clock.willReturn(now)
            val first = handler.handle(command)

            val second = handler.handle(command)

            assertEquals(AlreadyRegistered(first.user), second)
            repository.assertCount(1)
        }

    @Test
    fun `another user is registered next to an existing one`() =
        runTest {
            val other = UserMother.random()
            repository.save(other)
            clock.willReturn(now)

            val result = handler.handle(command)

            repository.assertCount(2)
            repository.assertContains(result.user)
            repository.assertContains(other)
        }

    @Test
    fun `an invalid user id is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(RegisterUserCommand("not-a-uuid")) }

            repository.assertEmpty()
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }
}
