package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.CharacterId
import mystery.game.backend.investigation.phone.domain.CharacterName
import mystery.game.backend.investigation.phone.domain.PhoneSender
import mystery.game.backend.investigation.phone.domain.SenderLabel
import mystery.game.backend.shared.mother.TestFaker

object PhoneSenderMother {
    fun known(
        character: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
    ): PhoneSender.Known = PhoneSender.Known(character, name)

    fun unknown(label: SenderLabel = SenderLabelMother.random()): PhoneSender.Unknown = PhoneSender.Unknown(label)

    fun random(): PhoneSender = if (TestFaker.faker.random.nextBoolean()) known() else unknown()
}
