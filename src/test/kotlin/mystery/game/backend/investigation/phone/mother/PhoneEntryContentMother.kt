package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.MediaKey
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneSender

object PhoneEntryContentMother {
    fun message(
        sender: PhoneSender = PhoneSenderMother.random(),
        content: MessageContent = MessageContentMother.random(),
    ): PhoneEntryContent.Message = PhoneEntryContent.Message(sender, content)

    fun call(
        caller: PhoneSender = PhoneSenderMother.random(),
        recording: MediaKey = MediaKeyMother.random(),
    ): PhoneEntryContent.Call = PhoneEntryContent.Call(caller, recording)

    fun random(): PhoneEntryContent = message()
}
