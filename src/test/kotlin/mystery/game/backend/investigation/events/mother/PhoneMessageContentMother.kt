package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.MessageText
import mystery.game.backend.investigation.events.domain.PhoneMessageContent

object PhoneMessageContentMother {
    fun text(text: MessageText = MessageTextMother.random()): PhoneMessageContent.Text = PhoneMessageContent.Text(text)

    fun image(key: MediaKey = MediaKeyMother.random()): PhoneMessageContent.Image = PhoneMessageContent.Image(key)

    fun voiceNote(key: MediaKey = MediaKeyMother.random()): PhoneMessageContent.VoiceNote = PhoneMessageContent.VoiceNote(key)

    fun random(): PhoneMessageContent = text()
}
