package mystery.game.backend.identity.user.domain

sealed interface UserProfile {
    data object NotProvided : UserProfile

    data class Provided(
        val givenName: GivenName,
        val surname: Surname,
        val email: Email,
    ) : UserProfile

    companion object {
        fun of(
            givenName: GivenName?,
            surname: Surname?,
            email: Email?,
        ): UserProfile =
            if (givenName != null && surname != null && email != null) {
                Provided(givenName, surname, email)
            } else {
                NotProvided
            }
    }
}
