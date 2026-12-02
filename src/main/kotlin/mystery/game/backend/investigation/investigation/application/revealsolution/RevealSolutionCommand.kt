package mystery.game.backend.investigation.investigation.application.revealsolution

data class RevealSolutionCommand(
    val investigationId: String,
    val stageId: String,
    val userId: String,
)
