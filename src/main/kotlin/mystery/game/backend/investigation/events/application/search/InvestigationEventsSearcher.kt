package mystery.game.backend.investigation.events.application.search

import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.PageSize
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.shared.id.InvestigationId

class InvestigationEventsSearcher(private val repository: InvestigationEventRepository) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        after: LastSeenSequence,
        limit: PageSize,
    ): List<InvestigationEvent> =
        repository.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, after, limit))
}
