package mystery.game.backend.investigation.investigation.domain

import java.util.UUID

@JvmInline
value class InvestigationId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): InvestigationId =
            try {
                InvestigationId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): InvestigationId = InvestigationId(uuid)
    }
}
