package mystery.game.backend.identity.user.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.identity.user.domain.FindUserCriteria.ById
import mystery.game.backend.identity.user.domain.UserRepository
import mystery.game.backend.identity.user.domain.UserProfile
import mystery.game.backend.identity.user.mother.EmailMother
import mystery.game.backend.identity.user.mother.GivenNameMother
import mystery.game.backend.identity.user.mother.SurnameMother
import mystery.game.backend.identity.user.mother.UserMother
import mystery.game.backend.identity.user.mother.UserProfileMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoUserRepository::class)
class MongoUserRepositoryTest(
    @Autowired private val repository: UserRepository,
    @Autowired private val documents: JpaUserRepository,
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

    @Test
    fun `a user with a profile round-trips its profile`() =
        runTest {
            val profile =
                UserProfileMother.provided(
                    givenName = GivenNameMother.of("Ada"),
                    surname = SurnameMother.of("Lovelace"),
                    email = EmailMother.of("ada@example.test"),
                )
            val user = UserMother.random(profile = profile)

            repository.save(user)

            assertEquals(profile, repository.find(ById(user.id))?.profile)
        }

    @Test
    fun `a user without a profile round-trips as not provided`() =
        runTest {
            val user = UserMother.withoutProfile()

            repository.save(user)

            assertEquals(UserProfile.NotProvided, repository.find(ById(user.id))?.profile)
        }

    @Test
    fun `a legacy document without profile fields loads as not provided`() =
        runTest {
            val id = UserIdMother.random()
            documents.save(JpaUser(id = id.value.toString(), registeredAt = Instant.parse("2026-01-01T00:00:00Z")))

            assertEquals(UserProfile.NotProvided, repository.find(ById(id))?.profile)
        }

    @Test
    fun `a document with only part of the profile loads as not provided`() =
        runTest {
            val id = UserIdMother.random()
            documents.save(JpaUser(id = id.value.toString(), registeredAt = Instant.parse("2026-01-01T00:00:00Z"), givenName = "Ada"))

            assertEquals(UserProfile.NotProvided, repository.find(ById(id))?.profile)
        }

    @Test
    fun `a stored profile that is not valid fails loudly`() =
        runTest {
            val id = UserIdMother.random()
            documents.save(
                JpaUser(
                    id = id.value.toString(),
                    registeredAt = Instant.parse("2026-01-01T00:00:00Z"),
                    givenName = "Ada",
                    surname = "Lovelace",
                    email = "not-an-email",
                ),
            )

            assertFailsWith<IllegalStateException> { repository.find(ById(id)) }
        }

    @Test
    fun `saving again overwrites the stored profile`() =
        runTest {
            val first = UserMother.random()
            val changed = UserMother.random(id = first.id, profile = UserProfileMother.random(), registeredAt = first.registeredAt)

            repository.save(first)
            repository.save(changed)

            assertEquals(changed.profile, repository.find(ById(first.id))?.profile)
        }
}
