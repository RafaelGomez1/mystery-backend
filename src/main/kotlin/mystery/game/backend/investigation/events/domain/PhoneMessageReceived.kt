package mystery.game.backend.investigation.events.domain

data class PhoneMessageReceived(
    val phoneEventId: PhoneEventId,
    val entryNumber: PhoneEntryNumber,
) : InvestigationEventPayload {
    override fun type(): EventType = EventType.PhoneMessageReceived

    override fun audience(): Audience = Audience.Everyone
}
