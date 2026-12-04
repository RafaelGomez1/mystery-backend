package mystery.game.backend.investigation.phone.application.search

import mystery.game.backend.investigation.phone.domain.LastSeenEntry
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.domain.PhoneAudio
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class SearchPhoneEntriesQueryHandler(
    repository: PhoneRepository,
    phoneAudio: PhoneAudio,
) {
    private val searcher = PhoneEntriesSearcher(repository, phoneAudio)

    suspend fun handle(query: SearchPhoneEntriesQuery): PhoneEntriesPage {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val caseId = CaseId.createOrElse(query.caseId) { InvalidCaseId(query.caseId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        val after = LastSeenEntry.createOrElse(query.afterEntry) { InvalidPhoneEntryNumber(query.afterEntry) }
        val limit = PageSize.createOrElse(query.limit) { InvalidPageSize(query.limit) }
        return searcher(investigationId, caseId, ownerId, after, limit)
    }
}
