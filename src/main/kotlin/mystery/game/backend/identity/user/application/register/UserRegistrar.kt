package mystery.game.backend.identity.user.application.register

import mystery.game.backend.identity.user.domain.FindUserCriteria.ById
import mystery.game.backend.identity.user.domain.User
import mystery.game.backend.identity.user.domain.UserRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.UserId

class UserRegistrar(
    private val repository: UserRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: UserId): RegisterUserResult {
        val existing = repository.find(ById(id))
        if (existing != null) return RegisterUserResult.AlreadyRegistered(existing)

        val user = User.register(id, clock.now())
        repository.save(user)
        return RegisterUserResult.Registered(user)
    }
}
