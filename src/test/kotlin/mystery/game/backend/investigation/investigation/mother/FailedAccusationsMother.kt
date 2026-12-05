package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.FailedAccusations
import mystery.game.backend.shared.mother.TestFaker

object FailedAccusationsMother {
    fun random(): FailedAccusations = of(TestFaker.faker.random.nextInt(0..<FailedAccusations.MAX_ACCUSATION_ATTEMPTS))

    fun none(): FailedAccusations = FailedAccusations.none()

    fun exhausted(): FailedAccusations = of(FailedAccusations.MAX_ACCUSATION_ATTEMPTS)

    fun of(raw: Int): FailedAccusations = FailedAccusations.createOrElse(raw) { error("Invalid test failed accusations: $raw") }
}
