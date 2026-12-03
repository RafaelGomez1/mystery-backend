package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.CharacterId
import mystery.game.backend.shared.mother.TestFaker

object CharacterIdMother {
    fun random(): CharacterId = of("character ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): CharacterId = CharacterId.createOrElse(raw) { error("Invalid test character id: $raw") }
}
