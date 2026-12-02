package mystery.game.backend.investigation.members.infrastructure.rest.registerdetective

import mystery.game.backend.infrastructure.api.RegisterDetectiveApi
import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.infrastructure.contract.RegisterDetectiveRequest
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommandHandler
import mystery.game.backend.shared.rest.setPartCookie
import org.springframework.web.bind.annotation.RestController

@RestController
class RegisterDetectiveController(
    private val handler: RegisterDetectiveCommandHandler,
) : RegisterDetectiveApi {
    private val mapper = RegisterDetectiveApiMapper()

    override suspend fun registerDetective(
        investigationId: String,
        registerDetectiveRequest: RegisterDetectiveRequest,
    ): MemberResponse {
        val registration = handler.handle(mapper.toCommand(investigationId, registerDetectiveRequest))
        setPartCookie(investigationId, registration.token.value)
        return mapper.toResponse(registration.member)
    }
}
