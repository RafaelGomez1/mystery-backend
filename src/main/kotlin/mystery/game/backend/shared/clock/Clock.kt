package mystery.game.backend.shared.clock

import java.time.OffsetDateTime

interface Clock {
    fun now(): OffsetDateTime
}
