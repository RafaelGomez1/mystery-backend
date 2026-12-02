package mystery.game.backend.investigation.events.domain

data class PhoneCallReceived(
    val phoneEventId: PhoneEventId,
    val caller: PhoneSender,
    val recording: MediaKey,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.PhoneCallReceived

    override fun audience(): Audience = Audience.Everyone
}
