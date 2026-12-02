package mystery.game.backend.cases.cases.domain

import java.util.UUID

@JvmInline
value class PurchaseId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): PurchaseId =
            try {
                PurchaseId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): PurchaseId = PurchaseId(uuid)
    }
}
