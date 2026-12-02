package mystery.game.backend.identity.user.mother

import mystery.game.backend.identity.user.domain.Email
import mystery.game.backend.identity.user.domain.GivenName
import mystery.game.backend.identity.user.domain.Surname
import mystery.game.backend.identity.user.domain.UserProfile

object UserProfileMother {
    fun random(): UserProfile.Provided = provided()

    fun provided(
        givenName: GivenName = GivenNameMother.random(),
        surname: Surname = SurnameMother.random(),
        email: Email = EmailMother.random(),
    ): UserProfile.Provided = UserProfile.Provided(givenName, surname, email)

    fun notProvided(): UserProfile = UserProfile.NotProvided
}
