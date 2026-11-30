package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.shared.mother.TestFaker

object HintCountMother {
    fun random(): HintCount = of(TestFaker.faker.random.nextInt(0..20))

    fun of(raw: Int): HintCount = HintCount.createOrElse(raw) { error("Invalid test hint count: $raw") }
}
