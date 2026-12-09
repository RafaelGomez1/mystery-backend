package mystery.game.backend.cases.cases.application.create

data class CreateCaseCommand(
    val ownerId: String,
    val caseReference: String,
)
