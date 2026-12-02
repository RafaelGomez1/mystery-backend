package mystery.game.backend.investigation.investigation.domain

import java.time.Duration

@JvmInline
value class PhoneDelay private constructor(val value: Duration) {
    companion object {
        fun createOrElse(
            rawSeconds: Long,
            onInvalid: () -> Throwable,
        ): PhoneDelay {
            if (rawSeconds < 0) throw onInvalid()
            return PhoneDelay(Duration.ofSeconds(rawSeconds))
        }
    }
}
