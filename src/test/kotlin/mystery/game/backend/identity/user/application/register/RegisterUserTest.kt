package mystery.game.backend.identity.user.application.register

import kotlinx.coroutines.test.runTest
import mystery.game.backend.identity.user.application.register.RegisterUserResult.AlreadyRegistered
import mystery.game.backend.identity.user.application.register.RegisterUserResult.Registered
import mystery.game.backend.identity.user.domain.Email
import mystery.game.backend.identity.user.domain.GivenName
import mystery.game.backend.identity.user.domain.Surname
import mystery.game.backend.identity.user.domain.User
import mystery.game.backend.identity.user.domain.exception.InvalidUserId
import mystery.game.backend.identity.user.fakes.FakeUserRepository
import mystery.game.backend.identity.user.mother.EmailMother
import mystery.game.backend.identity.user.mother.GivenNameMother
import mystery.game.backend.identity.user.mother.SurnameMother
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.identity.user.mother.UserProfileMother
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
    private val givenName = GivenNameMother.random()
    private val surname = SurnameMother.random()
    private val email = EmailMother.random()
    private val now = OffsetDateTime.parse("2026-12-01T10:00:00Z")

    private fun command(
        givenName: String? = this.givenName.value,
        surname: String? = this.surname.value,
        email: String? = this.email.value,
        userId: String = this.userId.value.toString(),
    ) = RegisterUserCommand(userId, givenName, surname, email)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        clock.resetFake()
    }

    @Test
    fun `a user signing in for the first time is registered with the profile at the current time`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command())

            val expected = User.register(userId, UserProfileMother.provided(givenName, surname, email), now)
            assertEquals(Registered(expected), result)
            repository.assertContains(expected)
        }

    @Test
    fun `a new user without profile claims is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = null, surname = null, email = null))

            val expected = User.register(userId, UserProfileMother.notProvided(), now)
            assertEquals(Registered(expected), result)
            repository.assertContains(expected)
        }

    @Test
    fun `a new user with partial profile claims is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(surname = null))

            assertEquals(UserProfileMother.notProvided(), result.user.profile)
            repository.assertContains(result.user)
        }

    @Test
    fun `profile claims are trimmed and the email is lowercased`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = "  Ada ", surname = " Lovelace ", email = " Ada@Example.COM "))

            val expected = UserProfileMother.provided(GivenNameMother.of("Ada"), SurnameMother.of("Lovelace"), EmailMother.of("ada@example.com"))
            assertEquals(expected, result.user.profile)
        }

    @Test
    fun `blank claims are treated as absent`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = "  ", surname = "", email = " "))

            assertEquals(UserProfileMother.notProvided(), result.user.profile)
            repository.assertContains(result.user)
        }

    @Test
    fun `a registered user without profile gets the profile filled and saved`() =
        runTest {
            val existing = UserMother.withoutProfile(id = userId)
            repository.save(existing)

            val result = handler.handle(command())

            val expected = existing.updateProfile(UserProfileMother.provided(givenName, surname, email))
            assertEquals(AlreadyRegistered(expected), result)
            assertEquals(existing.registeredAt, result.user.registeredAt)
            repository.assertCount(1)
            repository.assertContains(expected)
        }

    @Test
    fun `a registered user whose profile changed gets it updated and saved`() =
        runTest {
            val existing = UserMother.random(id = userId)

            repository.save(existing)
            val newEmail = EmailMother.of("changed-${existing.id.value}@example.com")

            val result = handler.handle(command(email = newEmail.value))

            val expected = UserMother.random(id = userId, profile = UserProfileMother.provided(givenName, surname, newEmail), registeredAt = existing.registeredAt)
            assertEquals(AlreadyRegistered(expected), result)
            repository.assertCount(1)
            repository.assertContains(expected)
            repository.assertDoesNotContain(existing)
        }

    @Test
    fun `a registered user with an unchanged profile is returned unchanged`() =
        runTest {
            val existing = UserMother.random(id = userId, profile = UserProfileMother.provided(givenName, surname, email))
            repository.save(existing)

            val result = handler.handle(command())

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in without claims keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            val result = handler.handle(command(givenName = null, surname = null, email = null))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with partial claims keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            val result = handler.handle(command(email = ""))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `registering twice keeps the first registration date`() =
        runTest {
            clock.willReturn(now)
            val first = handler.handle(command())

            val second = handler.handle(command())

            assertEquals(AlreadyRegistered(first.user), second)
            repository.assertCount(1)
        }

    @Test
    fun `another user is registered next to an existing one`() =
        runTest {
            val other = UserMother.random()
            repository.save(other)
            clock.willReturn(now)

            val result = handler.handle(command())

            repository.assertCount(2)
            repository.assertContains(result.user)
            repository.assertContains(other)
        }

    @Test
    fun `a new user with an invalid email is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(email = "not-an-email"))

            val expected = User.register(userId, UserProfileMother.notProvided(), now)
            assertEquals(Registered(expected), result)
            repository.assertContains(expected)
        }

    @Test
    fun `a new user with an invalid given name is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = "a".repeat(GivenName.MAX_LENGTH + 1)))

            assertEquals(Registered(User.register(userId, UserProfileMother.notProvided(), now)), result)
        }

    @Test
    fun `a registered user signing in with an invalid email keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            val result = handler.handle(command(email = "not-an-email"))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with an over-length email keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            val result = handler.handle(command(email = "a".repeat(Email.MAX_LENGTH) + "@example.com"))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with an invalid given name keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            val result = handler.handle(command(givenName = "a".repeat(GivenName.MAX_LENGTH + 1)))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with an invalid surname keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            val result = handler.handle(command(surname = "a".repeat(Surname.MAX_LENGTH + 1)))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `an invalid user id is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(command(userId = "not-a-uuid")) }

            repository.assertEmpty()
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command()) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }
}
