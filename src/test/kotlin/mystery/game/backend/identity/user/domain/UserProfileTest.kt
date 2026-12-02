package mystery.game.backend.identity.user.domain

import mystery.game.backend.identity.user.mother.EmailMother
import mystery.game.backend.identity.user.mother.GivenNameMother
import mystery.game.backend.identity.user.mother.SurnameMother
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.identity.user.mother.UserProfileMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class UserProfileTest {
    private val givenName = GivenNameMother.random()
    private val surname = SurnameMother.random()
    private val email = EmailMother.random()

    @Test
    fun `a profile with all three claims is provided`() {
        assertEquals(UserProfile.Provided(givenName, surname, email), UserProfile.of(givenName, surname, email))
    }

    @Test
    fun `a profile missing any claim is not provided`() {
        assertEquals(UserProfile.NotProvided, UserProfile.of(null, surname, email))
        assertEquals(UserProfile.NotProvided, UserProfile.of(givenName, null, email))
        assertEquals(UserProfile.NotProvided, UserProfile.of(givenName, surname, null))
        assertEquals(UserProfile.NotProvided, UserProfile.of(null, null, null))
    }

    @Test
    fun `updating with a provided profile replaces the current one`() {
        val user = UserMother.withoutProfile()
        val profile = UserProfileMother.random()

        val updated = user.updateProfile(profile)

        assertEquals(profile, updated.profile)
        assertEquals(user.id, updated.id)
        assertEquals(user.registeredAt, updated.registeredAt)
    }

    @Test
    fun `updating with a different provided profile replaces the current one`() {
        val user = UserMother.random(profile = UserProfileMother.provided(email = EmailMother.of("old@example.com")))
        val profile = UserProfileMother.provided(email = EmailMother.of("new@example.com"))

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
}
