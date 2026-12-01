package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.UserId
import java.util.UUID

object UserIdMother {
    fun random(): UserId = of(UUID.randomUUID().toString())

    fun of(raw: String): UserId = UserId.createOrElse(raw) { error("Invalid test user id: $raw") }
}
