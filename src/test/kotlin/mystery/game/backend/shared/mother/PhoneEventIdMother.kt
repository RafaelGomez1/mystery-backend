package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.mother.TestFaker

object PhoneEventIdMother {
    fun random(): PhoneEventId = of("event ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): PhoneEventId = PhoneEventId.createOrElse(raw) { error("Invalid test event: $raw") }
}
