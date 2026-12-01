package mystery.game.backend.investigation.events.infrastructure.persistence

import kotlinx.coroutines.flow.toList
import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.FindInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import org.springframework.data.domain.Limit

class MongoInvestigationEventRepository(
    private val repository: JpaInvestigationEventRepository,
) : InvestigationEventRepository {
    override suspend fun save(event: InvestigationEvent) {
        repository.save(event.toDocument())
    }

    override suspend fun find(criteria: FindInvestigationEventCriteria): InvestigationEvent? =
        when (criteria) {
            is FindInvestigationEventCriteria.LatestOf ->
                repository.findFirstByInvestigationIdOrderBySeqDesc(criteria.investigationId.value.toString())
        }?.toDomain()

    override suspend fun search(criteria: SearchInvestigationEventsCriteria): List<InvestigationEvent> =
        when (criteria) {
            is SearchInvestigationEventsCriteria.AfterSequence ->
                repository.findByInvestigationIdAndSeqGreaterThanOrderBySeqAsc(
                    criteria.investigationId.value.toString(),
                    criteria.after.value,
                    Limit.of(criteria.limit.value),
                )
        }.toList().map { it.toDomain() }

    override suspend fun exists(criteria: ExistsInvestigationEventCriteria): Boolean =
        when (criteria) {
            is ExistsInvestigationEventCriteria.BySequence ->
                repository.existsByInvestigationIdAndSeq(
                    criteria.investigationId.value.toString(),
                    criteria.sequence.value,
                )
        }
}
