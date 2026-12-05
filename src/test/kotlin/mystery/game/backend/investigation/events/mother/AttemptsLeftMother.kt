package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.AttemptsLeft
import mystery.game.backend.shared.mother.TestFaker

object AttemptsLeftMother {
    fun random(): AttemptsLeft = of(TestFaker.faker.random.nextInt(0..2))

    fun of(raw: Int): AttemptsLeft = AttemptsLeft.createOrElse(raw) { error("Invalid test attempts left: $raw") }
}
