package mystery.game.backend.identity.user.infrastructure.database

import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaUserRepository : CoroutineCrudRepository<JpaUser, String>
