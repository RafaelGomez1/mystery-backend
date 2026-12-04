package mystery.game.backend.investigation.events.domain

import java.util.UUID

@JvmInline
value class NoteId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): NoteId =
            try {
                NoteId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }
    }
}
