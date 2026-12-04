package mystery.game.backend.investigation.phone.application.search

import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.LastSeenEntry
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.domain.PhoneAudio
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.domain.exception.CaseNotFound
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class PhoneEntriesSearcher(
    private val repository: PhoneRepository,
    private val phoneAudio: PhoneAudio,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        caseId: CaseId,
        ownerId: UserId,
        after: LastSeenEntry,
        limit: PageSize,
    ): PhoneEntriesPage {
        val entries =
            (repository.find(FindPhoneCriteria.ByInvestigation(investigationId)) ?: throw PhoneNotFound(investigationId))
                .entriesAfter(after, limit)
        val withAudio = entries.filter { it.hasAudio() }.map { it.phoneEventId }
        val urls =
            if (withAudio.isEmpty()) {
                emptyMap()
            } else {
                phoneAudio.urlsOf(caseId, ownerId, withAudio) ?: throw CaseNotFound(caseId)
            }
        check(urls.keys.containsAll(withAudio)) { "The case ${caseId.value} has no audio for every phone entry of investigation ${investigationId.value}" }
        return PhoneEntriesPage(entries, urls)
    }
}
