package mystery.game.backend.investigation.board.mother

import mystery.game.backend.investigation.board.domain.CharacterName
import mystery.game.backend.shared.mother.TestFaker

object CharacterNameMother {
    fun random(): CharacterName = of(TestFaker.faker.name.name())

    fun of(raw: String): CharacterName = CharacterName.createOrElse(raw) { error("Invalid test character name: $raw") }
}
