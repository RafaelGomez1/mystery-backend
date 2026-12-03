package mystery.game.backend.investigation.phone.application.receive

data class ReceivePhoneEntryCommand(
    val investigationId: String,
    val phoneEventId: String,
    val entry: PhoneEntryToReceive,
)

sealed interface PhoneEntryToReceive {
    data class Message(val sender: PhoneSenderToReceive, val content: MessageContentToReceive) : PhoneEntryToReceive

    data class Call(val caller: PhoneSenderToReceive, val recording: String) : PhoneEntryToReceive
}

sealed interface PhoneSenderToReceive {
    data class Known(val characterId: String, val name: String) : PhoneSenderToReceive

    data class Unknown(val label: String) : PhoneSenderToReceive
}

sealed interface MessageContentToReceive {
    data class Text(val text: String) : MessageContentToReceive

    data class Image(val key: String) : MessageContentToReceive

    data class VoiceNote(val key: String) : MessageContentToReceive
}

sealed interface ReceivePhoneEntryResult {
    data class Received(val entryNumber: Int) : ReceivePhoneEntryResult

    data object AlreadyReceived : ReceivePhoneEntryResult
}
