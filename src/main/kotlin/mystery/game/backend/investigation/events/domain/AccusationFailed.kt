package mystery.game.backend.investigation.events.domain

data class AccusationFailed(
    val character: CharacterId,
    val attemptsLeft: AttemptsLeft,
) : InvestigationNotice {
    override fun type(): EventType = EventType.AccusationFailed

    override fun audience(): Audience = Audience.Everyone
}
