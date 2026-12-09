package mystery.game.backend.shared.casecontent

import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.PhoneEventId

data class PhoneEvent(
    val id: PhoneEventId,
    val trigger: Trigger,
    val delay: Delay,
    val action: PhoneAction,
)

sealed interface Trigger {
    data class StageUnlocked(val stage: StageId) : Trigger

    data class HintRevealed(val stage: StageId, val hint: HintId) : Trigger

    data class SolutionRevealed(val stage: StageId) : Trigger
}

sealed interface PhoneAction {
    data class Message(val sender: Sender, val content: MessageContent) : PhoneAction

    data class Call(val caller: Sender, val recording: ObjectKey) : PhoneAction
}

sealed interface MessageContent {
    data class Text(val text: MessageText) : MessageContent

    data class Image(val key: ObjectKey) : MessageContent

    data class VoiceNote(val key: ObjectKey) : MessageContent
}

sealed interface Sender {
    data class Known(val character: CharacterId) : Sender

    data class Unknown(val label: SenderLabel) : Sender
}
