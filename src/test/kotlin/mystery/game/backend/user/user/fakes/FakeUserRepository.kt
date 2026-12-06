package mystery.game.backend.user.user.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.user.user.domain.FindUserCriteria
import mystery.game.backend.user.user.domain.User
import mystery.game.backend.user.user.domain.UserRepository
import mystery.game.backend.shared.fakes.FakeRepository
import mystery.game.backend.shared.id.UserId

class FakeUserRepository :
    UserRepository,
    FakeRepository<UserId, User> {
    override val elements = mutableMapOf<UserId, User>()
    override val errors = mutableListOf<Throwable>()

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(user: User) {
        willFailWith { elements.saveOrUpdate(user, user.id) }
    }

    override suspend fun find(criteria: FindUserCriteria): User? =
        willFailWith {
            when (criteria) {
                is FindUserCriteria.ById -> elements[criteria.id]
                is FindUserCriteria.ByEmail -> elements.values.firstOrNull { it.email == criteria.email }
            }
        }
}
