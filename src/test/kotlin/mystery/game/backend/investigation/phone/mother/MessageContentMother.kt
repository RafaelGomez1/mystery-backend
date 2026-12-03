package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.MediaKey
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.MessageText

object MessageContentMother {
    fun text(text: MessageText = MessageTextMother.random()): MessageContent.Text = MessageContent.Text(text)

    fun image(key: MediaKey = MediaKeyMother.random()): MessageContent.Image = MessageContent.Image(key)

    fun voiceNote(key: MediaKey = MediaKeyMother.random()): MessageContent.VoiceNote = MessageContent.VoiceNote(key)

    fun random(): MessageContent = text()
}
