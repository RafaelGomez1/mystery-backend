package mystery.game.backend.investigation.phone.application.search

data class SearchPhoneEntriesQuery(
    val investigationId: String,
    val caseId: String,
    val ownerId: String,
    val afterEntry: Int,
    val limit: Int,
)
