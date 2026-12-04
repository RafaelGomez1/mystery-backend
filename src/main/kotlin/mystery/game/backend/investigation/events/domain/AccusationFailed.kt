package mystery.game.backend.investigation.events.domain

data class AccusationFailed(
    val character: CharacterId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.AccusationFailed

    override fun audience(): Audience = Audience.Everyone
}
