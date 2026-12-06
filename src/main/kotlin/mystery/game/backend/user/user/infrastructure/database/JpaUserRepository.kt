package mystery.game.backend.user.user.infrastructure.database

import org.springframework.data.mongodb.repository.Query
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaUserRepository : CoroutineCrudRepository<JpaUser, String> {
    @Query(value = "{ 'email': ?0 }", collation = "{ 'locale': 'en', 'strength': 2 }")
    suspend fun findByEmail(email: String): JpaUser?
}
