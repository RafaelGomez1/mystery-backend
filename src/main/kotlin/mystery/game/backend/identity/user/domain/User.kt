package mystery.game.backend.identity.user.domain

import mystery.game.backend.shared.id.UserId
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
    fun changeEmail(newEmail: Email): User = if (newEmail == email) this else copy(email = newEmail)

    fun updateProfile(newProfile: UserProfile): User =
        when (newProfile) {
            UserProfile.NotProvided -> this
            is UserProfile.Provided -> if (newProfile == profile) this else copy(profile = newProfile)
        }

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
