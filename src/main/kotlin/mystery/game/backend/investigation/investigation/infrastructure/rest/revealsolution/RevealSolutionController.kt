package mystery.game.backend.investigation.investigation.infrastructure.rest.revealsolution

import mystery.game.backend.infrastructure.api.RevealSolutionApi
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class RevealSolutionController(
    private val handler: RevealSolutionCommandHandler,
) : RevealSolutionApi {
    private val mapper = RevealSolutionApiMapper()

    override suspend fun revealSolution(
        investigationId: String,
        stageId: String,
    ) {
        handler.handle(mapper.toCommand(investigationId, stageId, authenticatedUserId()))
    }
}
