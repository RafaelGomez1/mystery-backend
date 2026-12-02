package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.CharacterName
import mystery.game.backend.shared.mother.TestFaker

object CharacterNameMother {
    fun random(): CharacterName = of("character name ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): CharacterName = CharacterName.createOrElse(raw) { error("Invalid test character name: $raw") }
}
