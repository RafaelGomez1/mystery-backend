package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime

interface DelayedEventRepository {
    suspend fun save(event: DelayedEvent)

    suspend fun search(criteria: SearchDelayedEventsCriteria): List<DelayedEvent>

    suspend fun delete(criteria: DeleteDelayedEventCriteria)
}

sealed interface SearchDelayedEventsCriteria {
    data class DueOf(
        val investigationId: InvestigationId,
        val at: OffsetDateTime,
        val limit: PageSize,
    ) : SearchDelayedEventsCriteria
}

sealed interface DeleteDelayedEventCriteria {
    data class ById(val id: DelayedEventId) : DeleteDelayedEventCriteria
}
