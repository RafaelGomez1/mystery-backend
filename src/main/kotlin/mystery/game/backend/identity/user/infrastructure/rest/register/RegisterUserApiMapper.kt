package mystery.game.backend.identity.user.infrastructure.rest.register

import mystery.game.backend.identity.user.application.register.RegisterUserCommand
import mystery.game.backend.identity.user.application.register.RegisterUserResult
import mystery.game.backend.infrastructure.contract.UserResponse

class RegisterUserApiMapper {
    fun toCommand(userId: String): RegisterUserCommand = RegisterUserCommand(userId = userId)

    fun toResponse(result: RegisterUserResult): UserResponse = UserResponse(id = result.user.id.value)
}
