package mystery.game.backend.investigation.investigation.infrastructure.rest.find

import mystery.game.backend.infrastructure.api.FindInvestigationApi
import mystery.game.backend.infrastructure.contract.InvestigationStateResponse
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class FindInvestigationController(
    private val handler: FindInvestigationQueryHandler,
) : FindInvestigationApi {
    private val mapper = FindInvestigationApiMapper()

    override suspend fun findInvestigation(
        investigationId: String,
        seat: String,
    ): InvestigationStateResponse {
        val participant = authenticatedParticipant()
        check(participant.investigationId == canonicalUuid(investigationId)) {
            "The authenticated seat belongs to another investigation than the requested one"
        }
        return mapper.toResponse(handler.handle(mapper.toQuery(investigationId, participant)), participant.role)
    }
}
