package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.SenderLabel
import mystery.game.backend.shared.mother.TestFaker

object SenderLabelMother {
    fun random(): SenderLabel = of("unknown caller ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): SenderLabel = SenderLabel.createOrElse(raw) { error("Invalid test unknown caller: $raw") }
}
