package mystery.game.backend.investigation.investigation.infrastructure.rest.startaccusation

import mystery.game.backend.infrastructure.api.StartAccusationApi
import mystery.game.backend.investigation.investigation.application.startaccusation.StartAccusationCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class StartAccusationController(
    private val handler: StartAccusationCommandHandler,
) : StartAccusationApi {
    private val mapper = StartAccusationApiMapper()

    override suspend fun startAccusation(investigationId: String) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId()))
    }
}
