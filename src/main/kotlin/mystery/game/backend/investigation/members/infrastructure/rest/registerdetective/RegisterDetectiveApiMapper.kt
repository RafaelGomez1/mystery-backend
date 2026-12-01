package mystery.game.backend.investigation.members.infrastructure.rest.registerdetective

import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.infrastructure.contract.RegisterDetectiveRequest
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommand
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.infrastructure.rest.MemberResponseMapper

class RegisterDetectiveApiMapper {
    private val responses = MemberResponseMapper()

    fun toCommand(
        investigationId: String,
        request: RegisterDetectiveRequest,
    ): RegisterDetectiveCommand = RegisterDetectiveCommand(investigationId = investigationId, inviteCode = request.inviteCode)

    fun toResponse(member: Member): MemberResponse = responses.toResponse(member)
}
