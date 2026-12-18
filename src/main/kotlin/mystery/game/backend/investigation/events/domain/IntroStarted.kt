package mystery.game.backend.investigation.events.domain

data object IntroStarted : InvestigationNotice {
    override fun type(): EventType = EventType.IntroStarted

    override fun audience(): Audience = Audience.Everyone
}
