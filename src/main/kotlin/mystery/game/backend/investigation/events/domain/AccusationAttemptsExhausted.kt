package mystery.game.backend.investigation.events.domain

data class AccusationAttemptsExhausted(
    val character: CharacterId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.AccusationAttemptsExhausted

    override fun audience(): Audience = Audience.Everyone
}
