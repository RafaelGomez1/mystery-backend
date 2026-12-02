package mystery.game.backend.identity.user.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.identity.user.domain.FindUserCriteria.ById
import mystery.game.backend.identity.user.domain.UserRepository
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import kotlin.test.assertEquals
import kotlin.test.assertNull

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoUserRepository::class)
class MongoUserRepositoryTest(
    @Autowired private val repository: UserRepository,
) {
    @Test
    fun `save then find round-trips a user`() =
        runTest {
            val user = UserMother.random()

            repository.save(user)

            assertEquals(user, repository.find(ById(user.id)))
        }

    @Test
    fun `finding an unknown user returns null`() =
        runTest {
            assertNull(repository.find(ById(UserIdMother.random())))
        }

    @Test
    fun `saving the same id twice keeps a single user`() =
        runTest {
            val first = UserMother.random()
            val second = UserMother.random(id = first.id)

            repository.save(first)
            repository.save(second)

            assertEquals(second, repository.find(ById(first.id)))
        }
}
