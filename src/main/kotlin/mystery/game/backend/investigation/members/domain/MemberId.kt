package mystery.game.backend.investigation.members.domain

import java.util.UUID

@JvmInline
value class MemberId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): MemberId =
            try {
                MemberId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): MemberId = MemberId(uuid)
    }
}
