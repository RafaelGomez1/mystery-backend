package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.Sender
import mystery.game.backend.shared.casecontent.SenderLabel

object SenderMother {
    fun known(character: CharacterId = CharacterIdMother.random()): Sender.Known = Sender.Known(character)

    fun unknown(label: SenderLabel = SenderLabelMother.random()): Sender.Unknown = Sender.Unknown(label)
}
