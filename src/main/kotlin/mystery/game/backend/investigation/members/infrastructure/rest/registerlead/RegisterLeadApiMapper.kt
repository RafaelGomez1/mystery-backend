package mystery.game.backend.investigation.members.infrastructure.rest.registerlead

import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommand
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.infrastructure.rest.MemberResponseMapper

class RegisterLeadApiMapper {
    private val responses = MemberResponseMapper()

    fun toCommand(
        investigationId: String,
        userId: String,
        existingToken: String?,
    ): RegisterLeadCommand = RegisterLeadCommand(investigationId = investigationId, userId = userId, existingToken = existingToken)

    fun toResponse(member: Member): MemberResponse = responses.toResponse(member)
}
