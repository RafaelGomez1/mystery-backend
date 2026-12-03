package mystery.game.backend.investigation.phone.domain

sealed interface PhoneEntryContent {
    data class Message(val sender: PhoneSender, val content: MessageContent) : PhoneEntryContent

    data class Call(val caller: PhoneSender, val recording: MediaKey) : PhoneEntryContent
}

sealed interface MessageContent {
    data class Text(val text: MessageText) : MessageContent

    data class Image(val key: MediaKey) : MessageContent

    data class VoiceNote(val key: MediaKey) : MessageContent
}
