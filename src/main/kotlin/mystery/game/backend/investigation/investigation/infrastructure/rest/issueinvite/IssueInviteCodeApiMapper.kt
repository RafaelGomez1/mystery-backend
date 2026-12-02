package mystery.game.backend.investigation.investigation.infrastructure.rest.issueinvite

import mystery.game.backend.infrastructure.contract.InviteCodeResponse
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommand
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeResult

class IssueInviteCodeApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
    ): IssueInviteCodeCommand = IssueInviteCodeCommand(investigationId, userId)

    fun toResponse(result: IssueInviteCodeResult): InviteCodeResponse =
        InviteCodeResponse(code = result.code.value, expiresAt = result.expiresAt)
}
