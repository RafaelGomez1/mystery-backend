package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.PhoneEventId
import mystery.game.backend.shared.mother.TestFaker

object PhoneEventIdMother {
    fun random(): PhoneEventId = of("phone event ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): PhoneEventId = PhoneEventId.createOrElse(raw) { error("Invalid test phone event id: $raw") }
}
