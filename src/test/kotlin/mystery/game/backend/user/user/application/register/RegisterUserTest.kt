package mystery.game.backend.user.user.application.register

import kotlinx.coroutines.test.runTest
import mystery.game.backend.user.user.application.register.RegisterUserResult.AlreadyRegistered
import mystery.game.backend.user.user.application.register.RegisterUserResult.Registered
import mystery.game.backend.user.user.domain.Email
import mystery.game.backend.user.user.domain.GivenName
import mystery.game.backend.user.user.domain.Surname
import mystery.game.backend.user.user.domain.User
import mystery.game.backend.user.user.domain.exception.EmailAlreadyRegistered
import mystery.game.backend.user.user.domain.exception.InvalidUserId
import mystery.game.backend.user.user.domain.exception.MissingEmail
import mystery.game.backend.user.user.fakes.FakeUserRepository
import mystery.game.backend.user.user.mother.EmailMother
import mystery.game.backend.user.user.mother.GivenNameMother
import mystery.game.backend.user.user.mother.SurnameMother
import mystery.game.backend.user.user.mother.UserMother
import mystery.game.backend.user.user.mother.UserProfileMother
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
    private val overLengthEmail = "a".repeat(Email.MAX_LENGTH + 1 - "@example.com".length) + "@example.com"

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
    fun `a user signing in for the first time is registered with email and profile at the current time`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command())

            val expected = User.register(userId, email, UserProfileMother.provided(givenName, surname), now)
            assertEquals(Registered(expected), result)
            repository.assertContains(expected)
        }

    @Test
    fun `a new user with an email but no names is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = null, surname = null))

            val expected = User.register(userId, email, UserProfileMother.notProvided(), now)
            assertEquals(Registered(expected), result)
            repository.assertContains(expected)
        }

    @Test
    fun `a new user with only one name is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(surname = null))

            assertEquals(UserProfileMother.notProvided(), result.user.profile)
            assertEquals(email, result.user.email)
            repository.assertContains(result.user)
        }

    @Test
    fun `blank names are treated as absent`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = "  ", surname = ""))

            assertEquals(UserProfileMother.notProvided(), result.user.profile)
            repository.assertContains(result.user)
        }

    @Test
    fun `a new user with an invalid given name is registered with no profile`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = "a".repeat(GivenName.MAX_LENGTH + 1)))

            assertEquals(Registered(User.register(userId, email, UserProfileMother.notProvided(), now)), result)
        }

    @Test
    fun `names are trimmed and the email is trimmed and lowercased`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(command(givenName = "  Ada ", surname = " Lovelace ", email = " Ada@Example.COM "))

            assertEquals(EmailMother.of("ada@example.com"), result.user.email)
            assertEquals(UserProfileMother.provided(GivenNameMother.of("Ada"), SurnameMother.of("Lovelace")), result.user.profile)
        }

    @Test
    fun `a new user without an email is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<MissingEmail> { handler.handle(command(email = null)) }

            repository.assertEmpty()
        }

    @Test
    fun `a new user with a blank email is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<MissingEmail> { handler.handle(command(email = "   ")) }

            repository.assertEmpty()
        }

    @Test
    fun `a new user with an invalid email is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<MissingEmail> { handler.handle(command(email = "not-an-email")) }

            repository.assertEmpty()
        }

    @Test
    fun `a new user with an over-length email is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<MissingEmail> { handler.handle(command(email = overLengthEmail)) }

            repository.assertEmpty()
        }

    @Test
    fun `a registered user signing in without an email is rejected and the stored user is untouched`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            assertFailsWith<MissingEmail> { handler.handle(command(email = null)) }

            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with an invalid email is rejected and the stored user is untouched`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            assertFailsWith<MissingEmail> { handler.handle(command(email = "not-an-email")) }

            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with an over-length email is rejected and the stored user is untouched`() =
        runTest {
            val existing = UserMother.random(id = userId)
            repository.save(existing)

            assertFailsWith<MissingEmail> { handler.handle(command(email = overLengthEmail)) }

            repository.assertContains(existing)
        }

    @Test
    fun `a registered user without profile gets the profile filled and saved`() =
        runTest {
            val existing = UserMother.withoutProfile(id = userId, email = email)
            repository.save(existing)

            val result = handler.handle(command())

            val expected = existing.updateProfile(UserProfileMother.provided(givenName, surname))
            assertEquals(AlreadyRegistered(expected), result)
            assertEquals(existing.registeredAt, result.user.registeredAt)
            repository.assertCount(1)
            repository.assertContains(expected)
        }

    @Test
    fun `a registered user whose email changed gets it updated and saved`() =
        runTest {
            val existing = UserMother.random(id = userId, profile = UserProfileMother.provided(givenName, surname))
            repository.save(existing)
            val newEmail = EmailMother.of("changed-${existing.id.value}@example.com")

            val result = handler.handle(command(email = newEmail.value))

            val expected = UserMother.random(id = userId, email = newEmail, profile = existing.profile, registeredAt = existing.registeredAt)
            assertEquals(AlreadyRegistered(expected), result)
            repository.assertCount(1)
            repository.assertContains(expected)
            repository.assertDoesNotContain(existing)
        }

    @Test
    fun `a registered user whose names changed gets the profile updated and saved`() =
        runTest {
            val existing = UserMother.random(id = userId, email = email, profile = UserProfileMother.provided(GivenNameMother.of("Old"), surname))
            repository.save(existing)

            val result = handler.handle(command(givenName = "New"))

            val expected = UserMother.random(id = userId, email = email, profile = UserProfileMother.provided(GivenNameMother.of("New"), surname), registeredAt = existing.registeredAt)
            assertEquals(AlreadyRegistered(expected), result)
            repository.assertCount(1)
            repository.assertContains(expected)
            repository.assertDoesNotContain(existing)
        }

    @Test
    fun `a registered user with unchanged email and profile is returned unchanged`() =
        runTest {
            val existing = UserMother.random(id = userId, email = email, profile = UserProfileMother.provided(givenName, surname))
            repository.save(existing)

            val result = handler.handle(command())

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in without names keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId, email = email)
            repository.save(existing)

            val result = handler.handle(command(givenName = null, surname = null))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user signing in with an invalid name keeps the stored profile`() =
        runTest {
            val existing = UserMother.random(id = userId, email = email)
            repository.save(existing)

            val result = handler.handle(command(surname = "a".repeat(Surname.MAX_LENGTH + 1)))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertContains(existing)
        }

    @Test
    fun `a registered user is found by email ignoring case and no second user is stored`() =
        runTest {
            val existing = UserMother.random(id = userId, email = EmailMother.of("ada@example.test"), profile = UserProfileMother.provided(givenName, surname))
            repository.save(existing)

            val result = handler.handle(command(email = " ADA@Example.TEST "))

            assertEquals(AlreadyRegistered(existing), result)
            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `an email owned by another user is rejected and nothing changes`() =
        runTest {
            val owner = UserMother.random(email = email)
            repository.save(owner)

            assertFailsWith<EmailAlreadyRegistered> { handler.handle(command(email = email.value.uppercase())) }

            repository.assertCount(1)
            repository.assertContains(owner)
        }

    @Test
    fun `an email owned by another user is rejected even when the id is already registered`() =
        runTest {
            val owner = UserMother.random(email = email)
            val signedIn = UserMother.random(id = userId)
            repository.save(owner)
            repository.save(signedIn)

            assertFailsWith<EmailAlreadyRegistered> { handler.handle(command()) }

            repository.assertCount(2)
            repository.assertContains(owner)
            repository.assertContains(signedIn)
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
