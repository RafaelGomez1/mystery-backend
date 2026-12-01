package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.shared.mother.TestFaker

object SequenceNumberMother {
    fun random(): SequenceNumber = of(TestFaker.faker.random.nextLong(1L, 1_000_000L))

    fun of(raw: Long): SequenceNumber = SequenceNumber.createOrElse(raw) { error("Invalid test sequence number: $raw") }
}
