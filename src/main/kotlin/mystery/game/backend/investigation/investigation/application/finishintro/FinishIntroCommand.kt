package mystery.game.backend.investigation.investigation.application.finishintro

data class FinishIntroCommand(
    val investigationId: String,
    val ownerId: String,
)
