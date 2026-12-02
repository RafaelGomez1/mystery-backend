package mystery.game.backend.identity.user.application.register

import mystery.game.backend.identity.user.domain.User

sealed interface RegisterUserResult {
    val user: User

    data class Registered(override val user: User) : RegisterUserResult

    data class AlreadyRegistered(override val user: User) : RegisterUserResult
}
