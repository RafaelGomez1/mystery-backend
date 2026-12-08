package mystery.game.backend.investigation.members.infrastructure.rest.registerlead

import mystery.game.backend.infrastructure.api.RegisterLeadApi
import mystery.game.backend.infrastructure.contract.MemberResponse
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.shared.rest.currentExchange
import mystery.game.backend.shared.rest.partCookieName
import mystery.game.backend.shared.rest.respondWithStatus
import mystery.game.backend.shared.rest.setPartCookie
import mystery.game.backend.shared.security.ParticipantRole
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class RegisterLeadController(
    private val handler: RegisterLeadCommandHandler,
) : RegisterLeadApi {
    private val mapper = RegisterLeadApiMapper()

    override suspend fun registerLead(
        investigationId: String,
    ): MemberResponse {
        val existingToken = currentExchange().request.cookies.getFirst(partCookieName(investigationId, ParticipantRole.LEAD))?.value
        val registration = handler.handle(mapper.toCommand(investigationId, authenticatedUserId(), existingToken))
        when (registration) {
            is MemberRegistration.Created -> setPartCookie(investigationId, ParticipantRole.LEAD, registration.token.value)
            is MemberRegistration.Existing -> respondWithStatus(HttpStatus.OK)
        }
        return mapper.toResponse(registration.member)
    }
}
