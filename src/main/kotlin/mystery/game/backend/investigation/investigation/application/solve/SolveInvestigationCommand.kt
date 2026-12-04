package mystery.game.backend.investigation.investigation.application.solve

data class SolveInvestigationCommand(
    val investigationId: String,
    val characterId: String,
    val userId: String,
)
