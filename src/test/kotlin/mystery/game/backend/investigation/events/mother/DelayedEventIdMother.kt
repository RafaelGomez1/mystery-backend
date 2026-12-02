package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.DelayedEventId
import java.util.UUID

object DelayedEventIdMother {
    fun random(): DelayedEventId = of(UUID.randomUUID().toString())

    fun of(raw: String): DelayedEventId = DelayedEventId.createOrElse(raw) { error("Invalid test delayed event id: $raw") }
}
