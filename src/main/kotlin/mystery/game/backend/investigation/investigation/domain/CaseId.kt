package mystery.game.backend.investigation.investigation.domain

import java.util.UUID

@JvmInline
value class CaseId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CaseId =
            try {
                CaseId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): CaseId = CaseId(uuid)
    }
}
