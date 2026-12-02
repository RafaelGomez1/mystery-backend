package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.HintId
import mystery.game.backend.shared.mother.TestFaker

object HintIdMother {
    fun random(): HintId = of("hint ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): HintId = HintId.createOrElse(raw) { error("Invalid test hint: $raw") }
}
