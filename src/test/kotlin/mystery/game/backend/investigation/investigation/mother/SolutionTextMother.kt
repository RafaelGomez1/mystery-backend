package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.SolutionText
import mystery.game.backend.shared.mother.TestFaker

object SolutionTextMother {
    fun random(): SolutionText = of("solution ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): SolutionText = SolutionText.createOrElse(raw) { error("Invalid test solution: $raw") }
}
