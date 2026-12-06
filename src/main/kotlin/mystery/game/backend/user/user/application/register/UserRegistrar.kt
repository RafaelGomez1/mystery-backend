package mystery.game.backend.user.user.application.register

import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.user.user.domain.Email
import mystery.game.backend.user.user.domain.FindUserCriteria.ByEmail
import mystery.game.backend.user.user.domain.User
import mystery.game.backend.user.user.domain.UserProfile
import mystery.game.backend.user.user.domain.UserRepository

class UserRegistrar(
    private val repository: UserRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        id: UserId,
        email: Email,
        profile: UserProfile,
    ): RegisterUserResult =
        repository.find(ByEmail(email))
            ?.let { user -> RegisterUserResult.AlreadyRegistered(user) }
            ?: createUser(id, email, profile)

    private suspend fun createUser(id: UserId, email: Email, profile: UserProfile): RegisterUserResult =
        User.register(id, email, profile, clock.now())
            .let { user ->
                repository.save(user)
                RegisterUserResult.Registered(user)
            }
}
