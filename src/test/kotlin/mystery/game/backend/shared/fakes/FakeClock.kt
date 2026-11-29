package mystery.game.backend.shared.fakes

import mystery.game.backend.shared.clock.Clock
import java.time.OffsetDateTime

class FakeClock : Clock {

    private val timestamps = ArrayDeque<OffsetDateTime>()

    fun willReturn(vararg values: OffsetDateTime) {
        timestamps.addAll(values)
    }

    fun willReturn(vararg values: String) {
        values.map(OffsetDateTime::parse).forEach(timestamps::addLast)
    }

    fun resetFake() {
        timestamps.clear()
    }

    override fun now(): OffsetDateTime =
        timestamps.removeFirstOrNull() ?: error("No return value defined for FakeClock")
}
