package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.CharacterName
import mystery.game.backend.investigation.investigation.domain.CharacterOutline

object CharacterOutlineMother {
    fun random(
        id: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
    ): CharacterOutline = CharacterOutline(id, name)
}
