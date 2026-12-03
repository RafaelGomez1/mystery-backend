package mystery.game.backend.cases.cases.application.characters

data class SearchCharactersQuery(
    val caseId: String,
    val seatCaseId: String,
    val ownerId: String,
)
