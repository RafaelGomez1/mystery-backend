package mystery.game.backend.investigation.investigation.infrastructure.rest.findculprit

import mystery.game.backend.infrastructure.api.FindCulpritApi
import mystery.game.backend.infrastructure.contract.CulpritResponse
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class FindCulpritController(
    private val handler: FindCulpritQueryHandler,
) : FindCulpritApi {
    private val mapper = FindCulpritApiMapper()

    override suspend fun findCulprit(
        investigationId: String,
        seat: String,
    ): CulpritResponse {
        val participant = authenticatedParticipant()
        check(participant.investigationId == canonicalUuid(investigationId)) {
            "The authenticated seat belongs to another investigation than the requested one"
        }
        return mapper.toResponse(handler.handle(mapper.toQuery(investigationId, participant)))
    }
}
