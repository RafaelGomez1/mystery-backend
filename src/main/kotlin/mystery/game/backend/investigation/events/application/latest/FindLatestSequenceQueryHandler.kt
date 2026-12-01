package mystery.game.backend.investigation.events.application.latest

import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.id.InvestigationId

class FindLatestSequenceQueryHandler(repository: InvestigationEventRepository) {
    private val finder = LatestSequenceFinder(repository)

    suspend fun handle(query: FindLatestSequenceQuery): LastSeenSequence {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        return finder(investigationId)
    }
}
