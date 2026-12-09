package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.MessageContent
import mystery.game.backend.shared.casecontent.MessageText
import mystery.game.backend.shared.casecontent.ObjectKey

object MessageContentMother {
    fun text(text: MessageText = MessageTextMother.random()): MessageContent.Text = MessageContent.Text(text)

    fun image(key: ObjectKey = ObjectKeyMother.random()): MessageContent.Image = MessageContent.Image(key)

    fun voiceNote(key: ObjectKey = ObjectKeyMother.random()): MessageContent.VoiceNote = MessageContent.VoiceNote(key)
}
