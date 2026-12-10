package mystery.game.backend.cases.catalogue.domain

import java.util.UUID

@JvmInline
value class CatalogueCaseId private constructor(val value: UUID) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CatalogueCaseId =
            try {
                CatalogueCaseId(UUID.fromString(raw))
            } catch (_: IllegalArgumentException) {
                throw onInvalid()
            }

        fun from(uuid: UUID): CatalogueCaseId = CatalogueCaseId(uuid)
    }
}
