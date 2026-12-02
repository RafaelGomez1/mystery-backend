package mystery.game.backend.investigation.events.domain

import java.time.Duration

@JvmInline
value class EventDelay private constructor(val value: Duration) {
    fun isImmediate(): Boolean = value.isZero

    companion object {
        fun none(): EventDelay = EventDelay(Duration.ZERO)

        fun createOrElse(
            rawSeconds: Long,
            onInvalid: () -> Throwable,
        ): EventDelay {
            if (rawSeconds < 0) throw onInvalid()
            return EventDelay(Duration.ofSeconds(rawSeconds))
        }
    }
}
