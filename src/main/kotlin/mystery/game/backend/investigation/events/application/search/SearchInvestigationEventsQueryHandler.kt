package mystery.game.backend.investigation.events.application.search

import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.PageSize
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.shared.id.InvestigationId

class SearchInvestigationEventsQueryHandler(repository: InvestigationEventRepository) {
    private val searcher = InvestigationEventsSearcher(repository)

    suspend fun handle(query: SearchInvestigationEventsQuery): List<InvestigationEvent> {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val after = LastSeenSequence.createOrElse(query.afterSequence) { InvalidSequenceNumber(query.afterSequence) }
        val limit = PageSize.createOrElse(query.limit) { InvalidPageSize(query.limit) }
        return searcher(investigationId, after, limit)
    }
}
