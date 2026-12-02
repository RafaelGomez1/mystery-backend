package mystery.game.backend.identity.user.domain

sealed interface UserProfile {
    data object NotProvided : UserProfile

    data class Provided(
        val givenName: GivenName,
        val surname: Surname,
    ) : UserProfile

    companion object {
        fun of(
            givenName: GivenName?,
            surname: Surname?,
        ): UserProfile =
            if (givenName != null && surname != null) {
                Provided(givenName, surname)
            } else {
                NotProvided
            }
    }
}
