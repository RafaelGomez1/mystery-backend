package mystery.game.backend.cases.cases.domain

import java.util.UUID

@JvmInline
value class HintId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): HintId =
            try {
                HintId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): HintId = HintId(uuid)
    }
}
