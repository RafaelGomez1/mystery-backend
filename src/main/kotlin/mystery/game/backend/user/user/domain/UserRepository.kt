package mystery.game.backend.user.user.domain

import mystery.game.backend.shared.id.UserId

interface UserRepository {
    suspend fun save(user: User)

    suspend fun find(criteria: FindUserCriteria): User?
}

sealed interface FindUserCriteria {
    data class ById(val id: UserId) : FindUserCriteria

    data class ByEmail(val email: Email) : FindUserCriteria
}
