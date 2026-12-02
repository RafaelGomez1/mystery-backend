package mystery.game.backend.user.user.mother

import mystery.game.backend.user.user.domain.GivenName
import mystery.game.backend.user.user.domain.Surname
import mystery.game.backend.user.user.domain.UserProfile

object UserProfileMother {
    fun random(): UserProfile.Provided = provided()

    fun provided(
        givenName: GivenName = GivenNameMother.random(),
        surname: Surname = SurnameMother.random(),
    ): UserProfile.Provided = UserProfile.Provided(givenName, surname)

    fun notProvided(): UserProfile = UserProfile.NotProvided
}
