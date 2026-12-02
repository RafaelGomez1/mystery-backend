package mystery.game.backend.investigation.events.domain

sealed interface InvestigationEventPayload {
    fun type(): EventType

    fun audience(): Audience

    fun isTerminal(): Boolean = false
}
