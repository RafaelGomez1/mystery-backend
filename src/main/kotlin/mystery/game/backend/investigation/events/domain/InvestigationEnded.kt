package mystery.game.backend.investigation.events.domain

data object InvestigationEnded : InvestigationNotice {
    override fun type(): EventType = EventType.InvestigationEnded

    override fun audience(): Audience = Audience.Everyone

    override fun isTerminal(): Boolean = true
}
