package mystery.game.backend.investigation.investigation.infrastructure.rest.revealhint

import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommand

class RevealHintApiMapper {
    fun toCommand(
        investigationId: String,
        stageId: String,
        hintId: String,
        userId: String,
    ): RevealHintCommand = RevealHintCommand(investigationId = investigationId, stageId = stageId, hintId = hintId, userId = userId)
}
