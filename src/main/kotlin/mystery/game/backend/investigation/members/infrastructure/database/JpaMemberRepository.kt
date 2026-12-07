package mystery.game.backend.investigation.members.infrastructure.database

import kotlinx.coroutines.flow.Flow
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaMemberRepository : CoroutineCrudRepository<JpaMember, String> {
    suspend fun findByIdAndInvestigationId(
        id: String,
        investigationId: String,
    ): JpaMember?

    suspend fun findByTokenHash(tokenHash: String): JpaMember?

    suspend fun findByDisplayKey(displayKey: String): JpaMember?

    suspend fun findByLeadKey(leadKey: String): JpaMember?

    fun findAllByInvestigationIdOrderByRegisteredAtAscIdAsc(investigationId: String): Flow<JpaMember>

    suspend fun existsByDetectiveKey(detectiveKey: String): Boolean

    suspend fun deleteByDisplayKey(displayKey: String): Long

    suspend fun deleteByLeadKey(leadKey: String): Long
}
