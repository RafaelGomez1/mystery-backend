package mystery.game.backend.investigation.investigation.infrastructure.rest.revealsolution

import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommand

class RevealSolutionApiMapper {
    fun toCommand(
        investigationId: String,
        stageId: String,
        userId: String,
    ): RevealSolutionCommand = RevealSolutionCommand(investigationId = investigationId, stageId = stageId, userId = userId)
}
