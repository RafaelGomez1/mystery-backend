package mystery.game.backend.cases.cases.domain

import java.time.Duration

@JvmInline
value class Delay private constructor(val value: Duration) {
    companion object {
        fun createOrElse(
            rawSeconds: Long,
            onInvalid: () -> Throwable,
        ): Delay {
            if (rawSeconds < 0) throw onInvalid()
            return Delay(Duration.ofSeconds(rawSeconds))
        }
    }
}
