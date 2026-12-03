package mystery.game.backend.investigation.members.application.authenticate

import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

data class AuthenticatedMember(
    val member: Member,
    val caseId: CaseId,
    val ownerId: UserId,
)
