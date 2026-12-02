package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.HintText
import mystery.game.backend.shared.mother.TestFaker

object HintTextMother {
    fun random(): HintText = of("hint text ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): HintText = HintText.createOrElse(raw) { error("Invalid test hint text: $raw") }
}
