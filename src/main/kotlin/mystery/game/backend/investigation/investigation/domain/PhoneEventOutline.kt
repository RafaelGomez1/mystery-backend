package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

data class PhoneEventOutline(
    val id: PhoneEventId,
    val delay: PhoneDelay,
    val action: PhoneActionOutline,
)

sealed interface PhoneActionOutline {
    data class Message(val sender: PhoneSenderOutline, val content: PhoneContentOutline) : PhoneActionOutline

    data class Call(val caller: PhoneSenderOutline, val recording: MediaKey) : PhoneActionOutline
}

sealed interface PhoneSenderOutline {
    data class Known(val character: CharacterId, val name: CharacterName) : PhoneSenderOutline

    data class Unknown(val label: SenderLabel) : PhoneSenderOutline
}

sealed interface PhoneContentOutline {
    data class Text(val text: MessageText) : PhoneContentOutline

    data class Image(val key: MediaKey) : PhoneContentOutline

    data class VoiceNote(val key: MediaKey) : PhoneContentOutline
}

sealed interface PhoneTrigger {
    data class StageUnlocked(val stage: StageId) : PhoneTrigger

    data class HintRevealed(val stage: StageId, val hint: HintId) : PhoneTrigger

    data class SolutionRevealed(val stage: StageId) : PhoneTrigger
}
