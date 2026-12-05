package mystery.game.backend.investigation.events.application.searchseats

import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.id.InvestigationId

class SearchSeatsQueryHandler(
    members: MemberRepository,
) {
    private val searcher = SeatsSearcher(members)

    suspend fun handle(query: SearchSeatsQuery): InvestigationSeats {
        val investigationId = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        return searcher(investigationId)
    }
}
