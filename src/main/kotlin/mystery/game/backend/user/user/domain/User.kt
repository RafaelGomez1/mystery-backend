package mystery.game.backend.user.user.domain

import mystery.game.backend.shared.id.UserId
import mystery.game.backend.user.user.domain.exception.EmailAlreadyRegistered
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class User private constructor(
    val id: UserId,
    val email: Email,
    val profile: UserProfile,
    val registeredAt: OffsetDateTime,
) {

    companion object {
        fun register(
            id: UserId,
            email: Email,
            profile: UserProfile,
            at: OffsetDateTime,
        ): User = User(id, email, profile, at.utc())

        fun restore(
            id: UserId,
            email: Email,
            profile: UserProfile,
            registeredAt: OffsetDateTime,
        ): User = User(id, email, profile, registeredAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
