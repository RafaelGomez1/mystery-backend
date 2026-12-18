package mystery.game.backend.investigation.investigation.infrastructure.rest.finishintro

import mystery.game.backend.infrastructure.api.FinishIntroApi
import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommandHandler
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class FinishIntroController(
    private val handler: FinishIntroCommandHandler,
) : FinishIntroApi {
    private val mapper = FinishIntroApiMapper()

    override suspend fun finishIntro(
        investigationId: String,
        seat: String,
    ) {
        val participant = authenticatedParticipant()
        check(participant.investigationId == canonicalUuid(investigationId)) {
            "The authenticated seat belongs to another investigation than the requested one"
        }
        handler.handle(mapper.toCommand(participant))
    }
}
