package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Character
import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.CharacterName
import mystery.game.backend.cases.cases.domain.ObjectKey

object CharacterMother {
    fun random(
        id: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
        portrait: ObjectKey = ObjectKeyMother.random(),
    ): Character = Character(id, name, portrait)

    fun distinct(count: Int): List<Character> = (1..count).map { random(id = CharacterIdMother.of("character-$it")) }
}
