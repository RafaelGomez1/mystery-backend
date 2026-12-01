package mystery.game.backend.investigation.investigation.infrastructure.persistence

import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaInvestigationRepository : CoroutineCrudRepository<JpaInvestigation, String> {
    suspend fun existsByDisplayCode(displayCode: String): Boolean

    suspend fun findByActiveKey(activeKey: String): JpaInvestigation?
}
