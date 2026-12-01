package mystery.game.backend.investigation.investigation.infrastructure.persistence

import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaInvestigationRepository : CoroutineCrudRepository<JpaInvestigation, String> {
    suspend fun findByDisplayCode(displayCode: String): JpaInvestigation?

    suspend fun findByActiveKey(activeKey: String): JpaInvestigation?
}
