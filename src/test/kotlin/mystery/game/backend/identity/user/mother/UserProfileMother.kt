package mystery.game.backend.identity.user.mother

import mystery.game.backend.identity.user.domain.GivenName
import mystery.game.backend.identity.user.domain.Surname
import mystery.game.backend.identity.user.domain.UserProfile

object UserProfileMother {
    fun random(): UserProfile.Provided = provided()

    fun provided(
        givenName: GivenName = GivenNameMother.random(),
        surname: Surname = SurnameMother.random(),
    ): UserProfile.Provided = UserProfile.Provided(givenName, surname)

    fun notProvided(): UserProfile = UserProfile.NotProvided
}
