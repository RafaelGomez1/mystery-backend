package mystery.game.backend.investigation.events.infrastructure.persistence

import kotlinx.coroutines.flow.Flow
import org.springframework.data.domain.Limit
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaInvestigationEventRepository : CoroutineCrudRepository<JpaInvestigationEvent, String> {
    fun findByInvestigationIdAndSeqGreaterThanOrderBySeqAsc(
        investigationId: String,
        seq: Long,
        limit: Limit,
    ): Flow<JpaInvestigationEvent>

    suspend fun findFirstByInvestigationIdOrderBySeqDesc(investigationId: String): JpaInvestigationEvent?

    suspend fun existsByInvestigationIdAndSeq(
        investigationId: String,
        seq: Long,
    ): Boolean
}
