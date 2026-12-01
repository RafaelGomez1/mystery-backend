package mystery.game.backend.investigation.events.application.search

data class SearchInvestigationEventsQuery(
    val investigationId: String,
    val afterSequence: Long,
    val limit: Int,
)
