package mystery.game.backend.identity.user.application.register

import mystery.game.backend.identity.user.domain.UserRepository
import mystery.game.backend.identity.user.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.UserId

class RegisterUserCommandHandler(
    repository: UserRepository,
    clock: Clock,
) {
    private val registrar = UserRegistrar(repository, clock)

    suspend fun handle(command: RegisterUserCommand): RegisterUserResult {
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        return registrar(userId)
    }
}
