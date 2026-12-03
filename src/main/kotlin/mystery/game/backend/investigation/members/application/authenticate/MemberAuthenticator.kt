package mystery.game.backend.investigation.members.application.authenticate

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.FindMemberCriteria.ByTokenHash
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken

class MemberAuthenticator(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
) {
    suspend operator fun invoke(token: MemberToken): AuthenticatedMember? {
        val member = members.find(ByTokenHash(token.hash())) ?: return null
        val investigation = investigations.find(ById(member.investigationId))?.takeIf { it.isActive() } ?: return null
        return AuthenticatedMember(member, investigation.caseId, investigation.userId)
    }
}
