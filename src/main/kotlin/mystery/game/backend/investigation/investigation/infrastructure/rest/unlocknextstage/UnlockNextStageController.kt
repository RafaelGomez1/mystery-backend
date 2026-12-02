package mystery.game.backend.investigation.investigation.infrastructure.rest.unlocknextstage

import mystery.game.backend.infrastructure.api.UnlockNextStageApi
import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommandHandler
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class UnlockNextStageController(
    private val handler: UnlockNextStageCommandHandler,
) : UnlockNextStageApi {
    private val mapper = UnlockNextStageApiMapper()

    override suspend fun unlockNextStage(
        investigationId: String,
        stageId: String,
    ) {
        handler.handle(mapper.toCommand(investigationId, stageId, authenticatedUserId()))
    }
}
