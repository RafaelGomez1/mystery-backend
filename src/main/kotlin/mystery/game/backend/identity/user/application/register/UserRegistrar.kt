package mystery.game.backend.identity.user.application.register

import mystery.game.backend.identity.user.domain.Email
import mystery.game.backend.identity.user.domain.FindUserCriteria.ById
import mystery.game.backend.identity.user.domain.User
import mystery.game.backend.identity.user.domain.UserProfile
import mystery.game.backend.identity.user.domain.UserRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.UserId

class UserRegistrar(
    private val repository: UserRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        id: UserId,
        email: Email,
        profile: UserProfile,
    ): RegisterUserResult {
        val existing = repository.find(ById(id))
        if (existing == null) {
            val user = User.register(id, email, profile, clock.now())
            repository.save(user)
            return RegisterUserResult.Registered(user)
        }

        val updated = existing.changeEmail(email).updateProfile(profile)
        if (updated != existing) repository.save(updated)
        return RegisterUserResult.AlreadyRegistered(updated)
    }
}
