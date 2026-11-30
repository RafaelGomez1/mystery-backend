package mystery.game.backend.investigation.investigation.application.create

data class CreateInvestigationCommand(
    val caseId: String,
    val userId: String,
)
