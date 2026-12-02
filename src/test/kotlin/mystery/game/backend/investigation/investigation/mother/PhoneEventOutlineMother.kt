package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.CharacterName
import mystery.game.backend.investigation.investigation.domain.MediaKey
import mystery.game.backend.investigation.investigation.domain.PhoneActionOutline
import mystery.game.backend.investigation.investigation.domain.PhoneContentOutline
import mystery.game.backend.investigation.investigation.domain.PhoneDelay
import mystery.game.backend.investigation.investigation.domain.PhoneEventId
import mystery.game.backend.investigation.investigation.domain.PhoneEventOutline
import mystery.game.backend.investigation.investigation.domain.PhoneSenderOutline
import mystery.game.backend.investigation.investigation.domain.SenderLabel
import mystery.game.backend.investigation.investigation.domain.MessageText

object PhoneEventOutlineMother {
    fun random(
        id: PhoneEventId = PhoneEventIdMother.random(),
        delay: PhoneDelay = PhoneDelayMother.random(),
        action: PhoneActionOutline = textMessage(),
    ): PhoneEventOutline = PhoneEventOutline(id, delay, action)

    fun knownSender(
        character: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
    ): PhoneSenderOutline.Known = PhoneSenderOutline.Known(character, name)

    fun unknownSender(label: SenderLabel = SenderLabelMother.random()): PhoneSenderOutline.Unknown =
        PhoneSenderOutline.Unknown(label)

    fun textMessage(
        sender: PhoneSenderOutline = knownSender(),
        text: MessageText = MessageTextMother.random(),
    ): PhoneActionOutline.Message = PhoneActionOutline.Message(sender, PhoneContentOutline.Text(text))

    fun imageMessage(
        sender: PhoneSenderOutline = knownSender(),
        key: MediaKey = MediaKeyMother.random(),
    ): PhoneActionOutline.Message = PhoneActionOutline.Message(sender, PhoneContentOutline.Image(key))

    fun voiceNoteMessage(
        sender: PhoneSenderOutline = knownSender(),
        key: MediaKey = MediaKeyMother.random(),
    ): PhoneActionOutline.Message = PhoneActionOutline.Message(sender, PhoneContentOutline.VoiceNote(key))

    fun call(
        caller: PhoneSenderOutline = knownSender(),
        recording: MediaKey = MediaKeyMother.random(),
    ): PhoneActionOutline.Call = PhoneActionOutline.Call(caller, recording)
}
