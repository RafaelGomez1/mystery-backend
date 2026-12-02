package mystery.game.backend.investigation.investigation.infrastructure.rest.finish

import mystery.game.backend.infrastructure.api.FinishInvestigationApi
import mystery.game.backend.investigation.investigation.application.finish.FinishInvestigationCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class FinishInvestigationController(
    private val handler: FinishInvestigationCommandHandler,
) : FinishInvestigationApi {
    private val mapper = FinishInvestigationApiMapper()

    override suspend fun finishInvestigation(investigationId: String) {
        handler.handle(mapper.toCommand(investigationId, authenticatedUserId()))
    }
}
