package mystery.game.backend.user.user.infrastructure.database

import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaUserRepository : CoroutineCrudRepository<JpaUser, String>
