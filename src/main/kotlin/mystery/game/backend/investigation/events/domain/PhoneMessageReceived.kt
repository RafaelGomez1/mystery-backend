package mystery.game.backend.investigation.events.domain

data class PhoneMessageReceived(
    val phoneEventId: PhoneEventId,
    val sender: PhoneSender,
    val content: PhoneMessageContent,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.PhoneMessageReceived

    override fun audience(): Audience = Audience.Everyone
}
