package mystery.game.backend.investigation.events.domain

sealed interface PhoneMessageContent {
    data class Text(val text: MessageText) : PhoneMessageContent

    data class Image(val key: MediaKey) : PhoneMessageContent

    data class VoiceNote(val key: MediaKey) : PhoneMessageContent
}
