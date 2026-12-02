package mystery.game.backend.investigation.events.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventId
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.DeleteDelayedEventCriteria
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import mystery.game.backend.shared.fakes.FakeRepository

class FakeDelayedEventRepository :
    DelayedEventRepository,
    FakeRepository<DelayedEventId, DelayedEvent> {
    override val elements = mutableMapOf<DelayedEventId, DelayedEvent>()
    override val errors = mutableListOf<Throwable>()

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(event: DelayedEvent) {
        willFailWith { elements.saveOrUpdate(event, event.id) }
    }

    override suspend fun search(criteria: SearchDelayedEventsCriteria): List<DelayedEvent> =
        willFailWith {
            when (criteria) {
                is SearchDelayedEventsCriteria.DueOf ->
                    elements.values
                        .filter { it.investigationId == criteria.investigationId }
                        .filter { !it.visibleAt.isAfter(criteria.at) }
                        .sortedWith(compareBy<DelayedEvent> { it.visibleAt.toInstant() }.thenBy { it.id.value })
                        .take(criteria.limit.value)
            }
        }

    override suspend fun delete(criteria: DeleteDelayedEventCriteria) {
        willFailWith {
            when (criteria) {
                is DeleteDelayedEventCriteria.ById -> elements.remove(criteria.id)
            }
        }
    }
}
