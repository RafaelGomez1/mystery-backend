package mystery.game.backend.investigation.events.domain

data class AccusationSucceeded(
    val character: CharacterId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.AccusationSucceeded

    override fun audience(): Audience = Audience.Everyone
}
