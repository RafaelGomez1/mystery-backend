package mystery.game.backend.investigation.investigation.infrastructure.rest.issueinvite

import mystery.game.backend.infrastructure.api.IssueInviteCodeApi
import mystery.game.backend.infrastructure.contract.InviteCodeResponse
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class IssueInviteCodeController(
    private val handler: IssueInviteCodeCommandHandler,
) : IssueInviteCodeApi {
    private val mapper = IssueInviteCodeApiMapper()

    override suspend fun issueInviteCode(investigationId: String): InviteCodeResponse =
        mapper.toResponse(handler.handle(mapper.toCommand(investigationId, authenticatedUserId())))
}
