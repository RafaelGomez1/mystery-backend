package mystery.game.backend.investigation.members.application.authenticate

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.FindMemberCriteria.ByTokenHash
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken

class MemberAuthenticator(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
) {
    suspend operator fun invoke(token: MemberToken): Member? {
        val member = members.find(ByTokenHash(token.hash())) ?: return null
        return member.takeIf { investigations.find(ById(it.investigationId))?.isActive() == true }
    }
}
