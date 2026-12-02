package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.flow.Flow
import org.springframework.data.domain.Limit
import org.springframework.data.domain.Sort
import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import java.time.Instant

interface JpaDelayedEventRepository : CoroutineCrudRepository<JpaDelayedEvent, String> {
    fun findByInvestigationIdAndVisibleAtLessThanEqual(
        investigationId: String,
        visibleAt: Instant,
        sort: Sort,
        limit: Limit,
    ): Flow<JpaDelayedEvent>
}
