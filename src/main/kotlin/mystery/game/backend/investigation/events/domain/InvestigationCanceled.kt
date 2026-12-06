package mystery.game.backend.investigation.events.domain

data object InvestigationCanceled : InvestigationNotice {
    override fun type(): EventType = EventType.InvestigationCanceled

    override fun audience(): Audience = Audience.Everyone

    override fun isTerminal(): Boolean = true
}
