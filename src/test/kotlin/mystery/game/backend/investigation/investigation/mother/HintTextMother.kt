package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.HintText
import mystery.game.backend.shared.mother.TestFaker

object HintTextMother {
    fun random(): HintText = of("hint ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): HintText = HintText.createOrElse(raw) { error("Invalid test hint: $raw") }
}
