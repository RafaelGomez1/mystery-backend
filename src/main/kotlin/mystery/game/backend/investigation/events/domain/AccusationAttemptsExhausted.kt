package mystery.game.backend.investigation.events.domain

data object AccusationAttemptsExhausted : InvestigationNotice {
    override fun type(): EventType = EventType.AccusationAttemptsExhausted

    override fun audience(): Audience = Audience.DisplayOnly
}
