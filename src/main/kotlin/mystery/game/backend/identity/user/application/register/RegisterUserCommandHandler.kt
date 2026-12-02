package mystery.game.backend.identity.user.application.register

import mystery.game.backend.identity.user.domain.Email
import mystery.game.backend.identity.user.domain.GivenName
import mystery.game.backend.identity.user.domain.Surname
import mystery.game.backend.identity.user.domain.UserProfile
import mystery.game.backend.identity.user.domain.UserRepository
import mystery.game.backend.identity.user.domain.exception.InvalidUserId
import mystery.game.backend.identity.user.domain.exception.MissingEmail
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.UserId

class RegisterUserCommandHandler(
    repository: UserRepository,
    clock: Clock,
) {
    private val registrar = UserRegistrar(repository, clock)

    suspend fun handle(command: RegisterUserCommand): RegisterUserResult {
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        val email = Email.createOrElse(command.email.orEmpty()) { MissingEmail(command.userId) }
        val profile =
            UserProfile.of(
                givenName = command.givenName.orIgnored { GivenName.createOrElse(it) { IgnoredClaim } },
                surname = command.surname.orIgnored { Surname.createOrElse(it) { IgnoredClaim } },
            )
        return registrar(userId, email, profile)
    }

    private inline fun <T> String?.orIgnored(parse: (String) -> T): T? =
        this?.takeUnless { it.isBlank() }?.let {
            try {
                parse(it)
            } catch (_: IgnoredClaim) {
                null
            }
        }

    private object IgnoredClaim : RuntimeException("Identity provider claim ignored")
}
