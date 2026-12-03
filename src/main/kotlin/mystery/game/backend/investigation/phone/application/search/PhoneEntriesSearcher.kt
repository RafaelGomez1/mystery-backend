package mystery.game.backend.investigation.phone.application.search

import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.LastSeenEntry
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.shared.id.InvestigationId

class PhoneEntriesSearcher(private val repository: PhoneRepository) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        after: LastSeenEntry,
        limit: PageSize,
    ): List<PhoneEntry> =
        (repository.find(FindPhoneCriteria.ByInvestigation(investigationId)) ?: throw PhoneNotFound(investigationId))
            .entriesAfter(after, limit)
}
