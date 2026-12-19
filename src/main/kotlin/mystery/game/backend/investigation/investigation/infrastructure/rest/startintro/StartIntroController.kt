package mystery.game.backend.investigation.investigation.infrastructure.rest.startintro

import mystery.game.backend.infrastructure.api.StartIntroApi
import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class StartIntroController(
    private val handler: StartIntroCommandHandler,
) : StartIntroApi {
    private val mapper = StartIntroApiMapper()

    override suspend fun startIntro(investigationId: String) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId()))
    }
}
