package mystery.game.backend.investigation.events.application.latest

import mystery.game.backend.investigation.events.domain.FindInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.shared.id.InvestigationId

class LatestSequenceFinder(private val repository: InvestigationEventRepository) {
    suspend operator fun invoke(investigationId: InvestigationId): LastSeenSequence =
        repository.find(FindInvestigationEventCriteria.LatestOf(investigationId))
            ?.let { LastSeenSequence.of(it.sequence) }
            ?: LastSeenSequence.none()
}
