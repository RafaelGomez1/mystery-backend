package mystery.game.backend.investigation.phone.application.search

import mystery.game.backend.investigation.phone.domain.LastSeenEntry
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.shared.id.InvestigationId

class SearchPhoneEntriesQueryHandler(repository: PhoneRepository) {
    private val searcher = PhoneEntriesSearcher(repository)

    suspend fun handle(query: SearchPhoneEntriesQuery): List<PhoneEntry> {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val after = LastSeenEntry.createOrElse(query.afterEntry) { InvalidPhoneEntryNumber(query.afterEntry) }
        val limit = PageSize.createOrElse(query.limit) { InvalidPageSize(query.limit) }
        return searcher(investigationId, after, limit)
    }
}
