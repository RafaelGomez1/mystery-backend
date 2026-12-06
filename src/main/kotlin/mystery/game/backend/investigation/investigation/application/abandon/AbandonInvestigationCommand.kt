package mystery.game.backend.investigation.investigation.application.abandon

data class AbandonInvestigationCommand(
    val investigationId: String,
    val userId: String,
)
