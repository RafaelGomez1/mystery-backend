package mystery.game.backend.investigation.members.application.search

import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria.ByInvestigation
import mystery.game.backend.shared.id.InvestigationId

class MembersSearcher(
    private val repository: MemberRepository,
) {
    suspend operator fun invoke(investigationId: InvestigationId): List<Member> = repository.search(ByInvestigation(investigationId))
}
