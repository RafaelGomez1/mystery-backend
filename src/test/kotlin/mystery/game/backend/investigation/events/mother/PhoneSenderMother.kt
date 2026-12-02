package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.CharacterName
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.SenderLabel

object PhoneSenderMother {
    fun known(
        character: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
    ): PhoneSender.Known = PhoneSender.Known(character, name)

    fun unknown(label: SenderLabel = SenderLabelMother.random()): PhoneSender.Unknown = PhoneSender.Unknown(label)

    fun random(): PhoneSender = known()
}
