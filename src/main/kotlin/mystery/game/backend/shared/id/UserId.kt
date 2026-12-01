package mystery.game.backend.shared.id

import java.util.UUID

@JvmInline
value class UserId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): UserId =
            try {
                UserId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): UserId = UserId(uuid)
    }
}
