package mystery.game.backend.investigation.investigation.infrastructure.rest.abandon

import mystery.game.backend.infrastructure.api.AbandonInvestigationApi
import mystery.game.backend.investigation.investigation.application.abandon.AbandonInvestigationCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class AbandonInvestigationController(
    private val handler: AbandonInvestigationCommandHandler,
) : AbandonInvestigationApi {
    private val mapper = AbandonInvestigationApiMapper()

    override suspend fun abandonInvestigation(investigationId: String) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId()))
    }
}
