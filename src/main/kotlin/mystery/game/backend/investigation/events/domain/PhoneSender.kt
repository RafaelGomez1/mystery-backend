package mystery.game.backend.investigation.events.domain

sealed interface PhoneSender {
    data class Known(val character: CharacterId, val name: CharacterName) : PhoneSender

    data class Unknown(val label: SenderLabel) : PhoneSender
}
