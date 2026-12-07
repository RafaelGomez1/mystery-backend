package mystery.game.backend.investigation.events.domain

data object AccusationStarted : InvestigationNotice {
    override fun type(): EventType = EventType.AccusationStarted

    override fun audience(): Audience = Audience.DisplayOnly
}
