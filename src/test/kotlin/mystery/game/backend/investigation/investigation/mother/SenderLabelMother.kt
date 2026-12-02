package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.SenderLabel
import mystery.game.backend.shared.mother.TestFaker

object SenderLabelMother {
    fun random(): SenderLabel = of("unknown caller ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): SenderLabel = SenderLabel.createOrElse(raw) { error("Invalid test sender label: $raw") }
}
