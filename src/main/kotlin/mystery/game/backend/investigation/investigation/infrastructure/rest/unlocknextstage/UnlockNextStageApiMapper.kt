package mystery.game.backend.investigation.investigation.infrastructure.rest.unlocknextstage

import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommand

class UnlockNextStageApiMapper {
    fun toCommand(
        investigationId: String,
        stageId: String,
        userId: String,
    ): UnlockNextStageCommand = UnlockNextStageCommand(investigationId = investigationId, stageId = stageId, userId = userId)
}
