package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.Sender
import mystery.game.backend.cases.cases.domain.SenderLabel

object SenderMother {
    fun known(character: CharacterId = CharacterIdMother.random()): Sender.Known = Sender.Known(character)

    fun unknown(label: SenderLabel = SenderLabelMother.random()): Sender.Unknown = Sender.Unknown(label)
}
