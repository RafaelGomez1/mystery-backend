package mystery.game.backend.investigation.phone.infrastructure.database

import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaPhoneRepository : CoroutineCrudRepository<JpaPhone, String>
