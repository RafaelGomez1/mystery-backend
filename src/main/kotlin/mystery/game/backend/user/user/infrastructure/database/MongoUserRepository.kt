package mystery.game.backend.user.user.infrastructure.database

import mystery.game.backend.user.user.domain.FindUserCriteria
import mystery.game.backend.user.user.domain.User
import mystery.game.backend.user.user.domain.UserRepository

class MongoUserRepository(
    private val repository: JpaUserRepository,
) : UserRepository {
    override suspend fun save(user: User) {
        repository.save(user.toDocument())
    }

    override suspend fun find(criteria: FindUserCriteria): User? =
        when (criteria) {
            is FindUserCriteria.ById -> repository.findById(criteria.id.value.toString())
            is FindUserCriteria.ByEmail -> repository.findByEmail(criteria.email.value)
        }?.toDomain()
}
