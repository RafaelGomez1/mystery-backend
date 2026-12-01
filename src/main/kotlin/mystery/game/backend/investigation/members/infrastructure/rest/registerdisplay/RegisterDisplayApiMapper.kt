package mystery.game.backend.investigation.members.infrastructure.rest.registerdisplay

import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.infrastructure.contract.RegisterDisplayRequest
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommand
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.infrastructure.rest.MemberResponseMapper

class RegisterDisplayApiMapper {
    private val responses = MemberResponseMapper()

    fun toCommand(
        investigationId: String,
        request: RegisterDisplayRequest,
    ): RegisterDisplayCommand = RegisterDisplayCommand(investigationId = investigationId, displayCode = request.displayCode)

    fun toResponse(member: Member): MemberResponse = responses.toResponse(member)
}
