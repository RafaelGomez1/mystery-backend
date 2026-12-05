package mystery.game.backend.investigation.events.application.searchseats

data class InvestigationSeats(
    val memberIds: Set<String>,
) {
    fun isSeated(memberId: String): Boolean = memberId in memberIds
}
