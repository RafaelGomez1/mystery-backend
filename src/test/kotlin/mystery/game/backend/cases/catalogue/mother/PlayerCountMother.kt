package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.PlayerCount
import mystery.game.backend.shared.mother.TestFaker

object PlayerCountMother {
    fun random(): PlayerCount {
        val min = TestFaker.faker.random.nextInt(1..6)
        return of(min, TestFaker.faker.random.nextInt(min..12))
    }

    fun of(
        min: Int,
        max: Int,
    ): PlayerCount = PlayerCount.createOrElse(min, max) { error("Invalid test player count: $min..$max") }
}
