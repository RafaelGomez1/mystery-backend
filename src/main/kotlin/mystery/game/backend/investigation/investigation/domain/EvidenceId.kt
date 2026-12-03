package mystery.game.backend.investigation.investigation.domain

import java.util.UUID

@JvmInline
value class EvidenceId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): EvidenceId =
            try {
                EvidenceId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }
    }
}
