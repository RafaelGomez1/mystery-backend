package mystery.game.backend.investigation.events.domain

data class PhoneCallReceived(
    val phoneEventId: PhoneEventId,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.PhoneCallReceived

    override fun audience(): Audience = Audience.DisplayOnly
}
