package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.DeleteDelayedEventCriteria
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria

class SavesThenFailsDelayedEventRepository(
    private val delegate: DelayedEventRepository,
) : DelayedEventRepository {
    override suspend fun save(event: DelayedEvent) {
        delegate.save(event)
        throw IllegalStateException("The delayed event was written and then the write failed")
    }

    override suspend fun search(criteria: SearchDelayedEventsCriteria): List<DelayedEvent> = delegate.search(criteria)

    override suspend fun delete(criteria: DeleteDelayedEventCriteria) = delegate.delete(criteria)
}
