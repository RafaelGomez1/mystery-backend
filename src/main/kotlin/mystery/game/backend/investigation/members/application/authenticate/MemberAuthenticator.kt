package mystery.game.backend.investigation.members.application.authenticate

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.FindMemberCriteria.ByTokenHash
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.shared.clock.Clock

class MemberAuthenticator(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(token: MemberToken): AuthenticatedMember? {
        val member = members.find(ByTokenHash(token.hash())) ?: return null
        val investigation = investigations.find(ById(member.investigationId))?.takeIf { it.isReadableAt(clock.now()) } ?: return null
        return AuthenticatedMember(member, investigation.caseId, investigation.userId)
    }
}
