package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.LastSeenEntry
import mystery.game.backend.shared.mother.TestFaker

object LastSeenEntryMother {
    fun random(): LastSeenEntry = of(TestFaker.faker.random.nextInt(0..1_000_000))

    fun none(): LastSeenEntry = of(0)

    fun of(raw: Int): LastSeenEntry = LastSeenEntry.createOrElse(raw) { error("Invalid test last seen entry: $raw") }
}
