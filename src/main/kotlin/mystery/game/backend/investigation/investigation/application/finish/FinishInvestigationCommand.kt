package mystery.game.backend.investigation.investigation.application.finish

data class FinishInvestigationCommand(
    val investigationId: String,
    val userId: String,
)
