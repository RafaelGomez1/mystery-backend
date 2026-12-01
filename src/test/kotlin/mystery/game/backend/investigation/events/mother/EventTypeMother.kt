package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.shared.mother.TestFaker

object EventTypeMother {
    fun random(): EventType = of("test.event${TestFaker.faker.random.nextInt(0..100_000)}")

    fun of(raw: String): EventType = EventType.createOrElse(raw) { error("Invalid test event type: $raw") }
}
