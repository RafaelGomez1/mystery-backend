package mystery.game.backend.investigation.events.application.searchseats

import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria.ByInvestigation
import mystery.game.backend.shared.id.InvestigationId

class SeatsSearcher(
    private val members: MemberRepository,
) {
    suspend operator fun invoke(investigationId: InvestigationId): InvestigationSeats =
        InvestigationSeats(members.search(ByInvestigation(investigationId)).map { it.id.value.toString() }.toSet())
}
