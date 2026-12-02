package mystery.game.backend.investigation.members.infrastructure.rest.registerdisplay

import mystery.game.backend.infrastructure.api.RegisterDisplayApi
import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.infrastructure.contract.RegisterDisplayRequest
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.shared.rest.setPartCookie
import org.springframework.web.bind.annotation.RestController

@RestController
class RegisterDisplayController(
    private val handler: RegisterDisplayCommandHandler,
) : RegisterDisplayApi {
    private val mapper = RegisterDisplayApiMapper()

    override suspend fun registerDisplay(
        investigationId: String,
        registerDisplayRequest: RegisterDisplayRequest,
    ): MemberResponse {
        val registration = handler.handle(mapper.toCommand(investigationId, registerDisplayRequest))
        setPartCookie(investigationId, registration.token.value)
        return mapper.toResponse(registration.member)
    }
}
