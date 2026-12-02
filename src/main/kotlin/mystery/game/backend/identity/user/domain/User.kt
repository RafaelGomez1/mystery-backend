package mystery.game.backend.identity.user.domain

import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class User private constructor(
    val id: UserId,
    val registeredAt: OffsetDateTime,
) {
    companion object {
        fun register(
            id: UserId,
            at: OffsetDateTime,
        ): User = User(id, at.utc())

        fun restore(
            id: UserId,
            registeredAt: OffsetDateTime,
        ): User = User(id, registeredAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
