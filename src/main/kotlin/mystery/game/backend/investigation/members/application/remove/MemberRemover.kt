package mystery.game.backend.investigation.members.application.remove

import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria.ById
import mystery.game.backend.investigation.members.domain.FindMemberCriteria.ByInvestigationAndId
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.exception.MemberNotFound
import mystery.game.backend.shared.id.InvestigationId

class MemberRemover(
    private val repository: MemberRepository,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        memberId: MemberId,
    ) {
        val member = repository.find(ByInvestigationAndId(investigationId, memberId)) ?: throw MemberNotFound(investigationId, memberId)
        repository.delete(ById(member.id))
    }
}
