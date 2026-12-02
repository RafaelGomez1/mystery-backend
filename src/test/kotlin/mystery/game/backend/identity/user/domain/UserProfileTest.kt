package mystery.game.backend.identity.user.domain

import mystery.game.backend.identity.user.mother.GivenNameMother
import mystery.game.backend.identity.user.mother.SurnameMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class UserProfileTest {
    private val givenName = GivenNameMother.random()
    private val surname = SurnameMother.random()

    @Test
    fun `a profile with both names is provided`() {
        assertEquals(UserProfile.Provided(givenName, surname), UserProfile.of(givenName, surname))
    }

    @Test
    fun `a profile missing any name is not provided`() {
        assertEquals(UserProfile.NotProvided, UserProfile.of(null, surname))
        assertEquals(UserProfile.NotProvided, UserProfile.of(givenName, null))
        assertEquals(UserProfile.NotProvided, UserProfile.of(null, null))
    }
}
