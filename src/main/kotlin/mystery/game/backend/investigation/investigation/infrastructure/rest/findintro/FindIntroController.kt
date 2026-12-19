package mystery.game.backend.investigation.investigation.infrastructure.rest.findintro

import mystery.game.backend.infrastructure.api.FindIntroApi
import mystery.game.backend.infrastructure.contract.IntroResponse
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQueryHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class FindIntroController(
    private val handler: FindIntroQueryHandler,
) : FindIntroApi {
    private val mapper = FindIntroApiMapper()

    override suspend fun findIntro(
        investigationId: String,
        seat: String,
    ): IntroResponse {
        val participant = authenticatedParticipant()
        check(participant.investigationId == canonicalUuid(investigationId)) {
            "The authenticated seat belongs to another investigation than the requested one"
        }
        return mapper.toResponse(handler.handle(mapper.toQuery(participant)))
    }
}
