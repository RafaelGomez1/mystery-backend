package mystery.game.backend.investigation.investigation.application.startaccusation

data class StartAccusationCommand(
    val investigationId: String,
    val userId: String,
)
