package mystery.game.backend.investigation.investigation.infrastructure.rest.abandon

import mystery.game.backend.investigation.investigation.application.abandon.AbandonInvestigationCommand

class AbandonInvestigationApiMapper {
    fun toCommand(
        investigationId: String,
        userId: String,
    ): AbandonInvestigationCommand = AbandonInvestigationCommand(investigationId = investigationId, userId = userId)
}
