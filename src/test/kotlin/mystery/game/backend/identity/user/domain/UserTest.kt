package mystery.game.backend.identity.user.domain

import mystery.game.backend.identity.user.mother.EmailMother
import mystery.game.backend.identity.user.mother.GivenNameMother
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.identity.user.mother.UserProfileMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class UserTest {
    @Test
    fun `changing to the same email returns the same user`() {
        val user = UserMother.random()

        assertSame(user, user.changeEmail(user.email))
    }

    @Test
    fun `changing to a different email replaces only the email`() {
        val user = UserMother.random(email = EmailMother.of("old@example.com"))
        val newEmail = EmailMother.of("new@example.com")

        val updated = user.changeEmail(newEmail)

        assertEquals(user.copyWithEmail(newEmail), updated)
        assertEquals(user.profile, updated.profile)
        assertEquals(user.registeredAt, updated.registeredAt)
    }

    @Test
    fun `updating with a provided profile replaces a missing one`() {
        val user = UserMother.withoutProfile()
        val profile = UserProfileMother.random()

        val updated = user.updateProfile(profile)

        assertEquals(profile, updated.profile)
        assertEquals(user.id, updated.id)
        assertEquals(user.email, updated.email)
        assertEquals(user.registeredAt, updated.registeredAt)
    }

    @Test
    fun `updating with a different provided profile replaces the current one`() {
        val user = UserMother.random(profile = UserProfileMother.provided(givenName = GivenNameMother.of("Old")))
        val profile = UserProfileMother.provided(givenName = GivenNameMother.of("New"))

        assertEquals(profile, user.updateProfile(profile).profile)
    }

    @Test
    fun `updating with an identical profile returns the same user`() {
        val user = UserMother.random()

        assertSame(user, user.updateProfile(user.profile))
    }

    @Test
    fun `updating with a not provided profile never overwrites`() {
        val user = UserMother.random()

        assertSame(user, user.updateProfile(UserProfileMother.notProvided()))
    }

    private fun User.copyWithEmail(email: Email) = UserMother.random(id = id, email = email, profile = profile, registeredAt = registeredAt)
}
