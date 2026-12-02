package mystery.game.backend.investigation.investigation.application.revealhint

data class RevealHintCommand(
    val investigationId: String,
    val stageId: String,
    val hintId: String,
    val userId: String,
)
