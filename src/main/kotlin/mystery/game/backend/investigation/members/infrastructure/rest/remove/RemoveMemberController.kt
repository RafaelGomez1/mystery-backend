package mystery.game.backend.investigation.members.infrastructure.rest.remove

import mystery.game.backend.infrastructure.api.RemoveMemberApi
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class RemoveMemberController(
    private val handler: RemoveMemberCommandHandler,
) : RemoveMemberApi {
    private val mapper = RemoveMemberApiMapper()

    override suspend fun removeMember(
        investigationId: String,
        memberId: String,
    ) {
        handler.handle(mapper.toCommand(investigationId, memberId, authenticatedUserId()))
    }
}
