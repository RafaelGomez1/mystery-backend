package mystery.game.backend.investigation.members.application.search

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria.ByInvestigation
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class MembersSearcher(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        ownerId: UserId,
    ): List<Member> {
        investigations.find(ByIdAndOwner(investigationId, ownerId)) ?: throw InvestigationNotFound(investigationId)
        return members.search(ByInvestigation(investigationId))
    }
}
