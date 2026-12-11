package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.Difficulty
import mystery.game.backend.shared.mother.TestFaker

object DifficultyMother {
    fun random(): Difficulty = Difficulty.entries[TestFaker.faker.random.nextInt(Difficulty.entries.size)]

    fun of(raw: String): Difficulty = Difficulty.createOrElse(raw) { error("Invalid test difficulty: $raw") }
}
