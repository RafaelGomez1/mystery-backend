package mystery.game.backend.identity.user.infrastructure.rest.register

import mystery.game.backend.identity.user.application.register.RegisterUserCommand
import mystery.game.backend.identity.user.application.register.RegisterUserResult
import mystery.game.backend.identity.user.domain.UserProfile
import mystery.game.backend.infrastructure.contract.UserResponse
import mystery.game.backend.shared.security.IdTokenClaims

class RegisterUserApiMapper {
    fun toCommand(
        userId: String,
        claims: IdTokenClaims,
    ): RegisterUserCommand =
        RegisterUserCommand(
            userId = userId,
            givenName = claims.givenName,
            surname = claims.surname,
            email = claims.email,
        )

    fun toResponse(result: RegisterUserResult): UserResponse =
        when (val profile = result.user.profile) {
            UserProfile.NotProvided -> UserResponse(id = result.user.id.value, email = result.user.email.value)
            is UserProfile.Provided ->
                UserResponse(
                    id = result.user.id.value,
                    email = result.user.email.value,
                    givenName = profile.givenName.value,
                    surname = profile.surname.value,
                )
        }
}
