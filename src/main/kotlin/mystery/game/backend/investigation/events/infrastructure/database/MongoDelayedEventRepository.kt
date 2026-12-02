package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.flow.toList
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.DeleteDelayedEventCriteria
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import org.springframework.data.domain.Limit
import org.springframework.data.domain.Sort

class MongoDelayedEventRepository(
    private val repository: JpaDelayedEventRepository,
) : DelayedEventRepository {
    override suspend fun save(event: DelayedEvent) {
        repository.save(event.toDocument())
    }

    override suspend fun search(criteria: SearchDelayedEventsCriteria): List<DelayedEvent> =
        when (criteria) {
            is SearchDelayedEventsCriteria.DueOf ->
                repository.findByInvestigationIdAndVisibleAtLessThanEqual(
                    criteria.investigationId.value.toString(),
                    criteria.at.toInstant(),
                    Sort.by(Sort.Order.asc("visibleAt"), Sort.Order.asc("id")),
                    Limit.of(criteria.limit.value),
                )
        }.toList().map { it.toDomain() }

    override suspend fun delete(criteria: DeleteDelayedEventCriteria) {
        when (criteria) {
            is DeleteDelayedEventCriteria.ById -> repository.deleteById(criteria.id.value.toString())
        }
    }
}
