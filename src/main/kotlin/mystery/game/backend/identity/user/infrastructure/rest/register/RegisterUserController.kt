package mystery.game.backend.identity.user.infrastructure.rest.register

import mystery.game.backend.identity.user.application.register.RegisterUserCommandHandler
import mystery.game.backend.infrastructure.api.RegisterUserApi
import mystery.game.backend.infrastructure.contract.UserResponse
import mystery.game.backend.shared.security.IdTokenProfileExtractor
import mystery.game.backend.shared.security.authenticatedAccessTokenSubject
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class RegisterUserController(
    private val handler: RegisterUserCommandHandler,
    private val idTokenProfileExtractor: IdTokenProfileExtractor,
) : RegisterUserApi {
    private val mapper = RegisterUserApiMapper()

    override suspend fun registerUser(xIdToken: String): UserResponse {
        val claims = idTokenProfileExtractor.extract(xIdToken, authenticatedAccessTokenSubject())
        return mapper.toResponse(handler.handle(mapper.toCommand(authenticatedUserId(), claims)))
    }
}
