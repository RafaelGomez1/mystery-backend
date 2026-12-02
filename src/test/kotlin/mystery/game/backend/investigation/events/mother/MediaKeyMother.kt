package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.MediaKey
import java.util.UUID

object MediaKeyMother {
    fun random(): MediaKey = of("media/${UUID.randomUUID()}.png")

    fun of(raw: String): MediaKey = MediaKey.createOrElse(raw) { error("Invalid test media key: $raw") }
}
