package mystery.game.backend.cases.cases.domain

import java.util.UUID

@JvmInline
value class CaseReference private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CaseReference =
            try {
                CaseReference(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): CaseReference = CaseReference(uuid)
    }
}
