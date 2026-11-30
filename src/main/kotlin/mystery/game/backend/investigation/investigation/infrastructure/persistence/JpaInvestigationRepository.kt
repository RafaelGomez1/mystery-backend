package mystery.game.backend.investigation.investigation.infrastructure.persistence

import kotlinx.coroutines.flow.Flow
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaInvestigationRepository : CoroutineCrudRepository<JpaInvestigation, String> {
    fun findAllByCaseId(caseId: String): Flow<JpaInvestigation>

    fun findAllByUserId(userId: String): Flow<JpaInvestigation>
}
