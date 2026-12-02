package mystery.game.backend.user.user.application.register

import mystery.game.backend.user.user.domain.User

sealed interface RegisterUserResult {
    val user: User

    data class Registered(override val user: User) : RegisterUserResult

    data class AlreadyRegistered(override val user: User) : RegisterUserResult
}
