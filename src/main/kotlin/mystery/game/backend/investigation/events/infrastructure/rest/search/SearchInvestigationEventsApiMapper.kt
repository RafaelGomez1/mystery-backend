package mystery.game.backend.investigation.events.infrastructure.rest.search

import mystery.game.backend.infrastructure.contract.InvestigationEventResponse
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventResponseMapper

class SearchInvestigationEventsApiMapper {
    private val responses = InvestigationEventResponseMapper()

    fun toQuery(
        investigationId: String,
        afterSequence: Long,
        limit: Int,
    ): SearchInvestigationEventsQuery = SearchInvestigationEventsQuery(investigationId, afterSequence, limit)

    fun toResponse(event: InvestigationEvent): InvestigationEventResponse = responses.toResponse(event)
}
