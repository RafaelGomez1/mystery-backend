package mystery.game.backend.investigation.events.domain

import java.util.UUID

@JvmInline
value class DelayedEventId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DelayedEventId =
            try {
                DelayedEventId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): DelayedEventId = DelayedEventId(uuid)
    }
}
