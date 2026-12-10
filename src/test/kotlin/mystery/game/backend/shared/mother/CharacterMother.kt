package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.CharacterName

object CharacterMother {
    fun random(
        id: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
    ): Character = Character(id, name)

    fun distinct(count: Int): List<Character> = (1..count).map { random(id = CharacterIdMother.of("character-$it")) }
}
