package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Character
import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.CharacterName

object CharacterMother {
    fun random(
        id: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
    ): Character = Character(id, name)

    fun distinct(count: Int): List<Character> = (1..count).map { random(id = CharacterIdMother.of("character-$it")) }
}
