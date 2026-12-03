package mystery.game.backend.investigation.phone.application.search

data class SearchPhoneEntriesQuery(
    val investigationId: String,
    val afterEntry: Int,
    val limit: Int,
)
