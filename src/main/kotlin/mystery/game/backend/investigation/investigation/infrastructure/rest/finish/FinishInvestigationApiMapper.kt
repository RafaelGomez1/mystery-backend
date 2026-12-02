package mystery.game.backend.investigation.investigation.infrastructure.rest.finish

import mystery.game.backend.investigation.investigation.application.finish.FinishInvestigationCommand

class FinishInvestigationApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
    ): FinishInvestigationCommand = FinishInvestigationCommand(investigationId = investigationId, userId = userId)
}
