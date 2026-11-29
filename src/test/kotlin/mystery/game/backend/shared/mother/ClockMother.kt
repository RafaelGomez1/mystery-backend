package mystery.game.backend.shared.mother

import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

object ClockMother {

    private val UTC_CLOCK: Clock = Clock.systemUTC()

    fun now(): OffsetDateTime = OffsetDateTime.now(UTC_CLOCK).truncatedTo(ChronoUnit.MICROS)

    fun zoneOffset(): ZoneOffset = ZoneOffset.UTC
}
