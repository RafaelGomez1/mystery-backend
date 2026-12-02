package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.SolutionText
import mystery.game.backend.shared.mother.TestFaker

object SolutionTextMother {
    fun random(): SolutionText = of("solution ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): SolutionText = SolutionText.createOrElse(raw) { error("Invalid test solution: $raw") }
}
