package mystery.game.backend.investigation.events.domain

data object BoardUpdated : InvestigationNotice {
    override fun type(): EventType = EventType.BoardUpdated

    override fun audience(): Audience = Audience.DisplayOnly
}
