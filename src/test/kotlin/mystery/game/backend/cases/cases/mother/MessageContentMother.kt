package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.MessageContent
import mystery.game.backend.cases.cases.domain.MessageText
import mystery.game.backend.cases.cases.domain.ObjectKey

object MessageContentMother {
    fun text(text: MessageText = MessageTextMother.random()): MessageContent.Text = MessageContent.Text(text)

    fun image(key: ObjectKey = ObjectKeyMother.random()): MessageContent.Image = MessageContent.Image(key)

    fun voiceNote(key: ObjectKey = ObjectKeyMother.random()): MessageContent.VoiceNote = MessageContent.VoiceNote(key)
}
