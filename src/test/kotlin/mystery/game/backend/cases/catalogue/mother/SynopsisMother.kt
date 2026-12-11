package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.Synopsis
import mystery.game.backend.shared.mother.TestFaker

object SynopsisMother {
    fun random(): Synopsis = of("synopsis ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): Synopsis = Synopsis.createOrElse(raw) { error("Invalid test synopsis: $raw") }
}
