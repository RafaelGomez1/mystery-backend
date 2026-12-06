package mystery.game.backend.user.user.domain

interface UserRepository {
    suspend fun save(user: User)

    suspend fun find(criteria: FindUserCriteria): User?
}

sealed interface FindUserCriteria {
    data class ByEmail(val email: Email) : FindUserCriteria
}
