package mystery.game.backend.investigation.events.domain

sealed interface EventContent {
    data class Notice(val payload: InvestigationEventPayload) : EventContent

    data class PhoneMessage(
        val phoneEventId: PhoneEventId,
        val sender: PhoneSender,
        val content: PhoneMessageContent,
    ) : EventContent

    data class PhoneCall(
        val phoneEventId: PhoneEventId,
        val caller: PhoneSender,
        val recording: MediaKey,
    ) : EventContent
}
