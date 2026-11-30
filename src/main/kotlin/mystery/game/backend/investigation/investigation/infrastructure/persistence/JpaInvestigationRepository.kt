package mystery.game.backend.investigation.investigation.infrastructure.persistence

import kotlinx.coroutines.flow.Flow
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaInvestigationRepository : CoroutineCrudRepository<JpaInvestigation, String> {
    suspend fun findByDisplayCode(displayCode: String): JpaInvestigation?

    suspend fun findByActiveKey(activeKey: String): JpaInvestigation?

    fun findAllByCaseId(caseId: String): Flow<JpaInvestigation>

    fun findAllByUserId(userId: String): Flow<JpaInvestigation>
}
