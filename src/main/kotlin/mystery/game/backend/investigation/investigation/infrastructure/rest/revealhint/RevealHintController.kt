package mystery.game.backend.investigation.investigation.infrastructure.rest.revealhint

import mystery.game.backend.infrastructure.api.RevealHintApi
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class RevealHintController(
    private val handler: RevealHintCommandHandler,
) : RevealHintApi {
    private val mapper = RevealHintApiMapper()

    override suspend fun revealHint(
        investigationId: String,
        stageId: String,
        hintId: String,
    ) {
        handler.handle(mapper.toCommand(investigationId, stageId, hintId, authenticatedUserId()))
    }
}
