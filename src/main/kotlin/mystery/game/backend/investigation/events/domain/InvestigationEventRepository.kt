package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.InvestigationId

interface InvestigationEventRepository {
    suspend fun save(event: InvestigationEvent)

    suspend fun find(criteria: FindInvestigationEventCriteria): InvestigationEvent?

    suspend fun search(criteria: SearchInvestigationEventsCriteria): List<InvestigationEvent>

    suspend fun exists(criteria: ExistsInvestigationEventCriteria): Boolean
}

sealed interface ExistsInvestigationEventCriteria {
    data class BySequence(
        val investigationId: InvestigationId,
        val sequence: SequenceNumber,
    ) : ExistsInvestigationEventCriteria
}

sealed interface FindInvestigationEventCriteria {
    data class LatestOf(val investigationId: InvestigationId) : FindInvestigationEventCriteria
}

sealed interface SearchInvestigationEventsCriteria {
    data class AfterSequence(
        val investigationId: InvestigationId,
        val after: LastSeenSequence,
        val limit: PageSize,
    ) : SearchInvestigationEventsCriteria
}
