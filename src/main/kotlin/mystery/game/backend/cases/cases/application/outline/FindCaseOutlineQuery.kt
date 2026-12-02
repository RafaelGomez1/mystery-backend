package mystery.game.backend.cases.cases.application.outline

data class FindCaseOutlineQuery(
    val caseId: String,
    val ownerId: String,
)
