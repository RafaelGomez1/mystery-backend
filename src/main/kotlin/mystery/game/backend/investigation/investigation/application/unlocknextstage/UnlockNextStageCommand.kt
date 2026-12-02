package mystery.game.backend.investigation.investigation.application.unlocknextstage

data class UnlockNextStageCommand(
    val investigationId: String,
    val stageId: String,
    val userId: String,
)
