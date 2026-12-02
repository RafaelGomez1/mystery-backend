package mystery.game.backend.user.user.application.register

data class RegisterUserCommand(
    val userId: String,
    val givenName: String?,
    val surname: String?,
    val email: String?,
)
