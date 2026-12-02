package mystery.game.backend.user.user.mother

import mystery.game.backend.user.user.domain.Email
import mystery.game.backend.user.user.domain.User
import mystery.game.backend.user.user.domain.UserProfile
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.ClockMother
import mystery.game.backend.shared.mother.UserIdMother
import java.time.OffsetDateTime

object UserMother {
    fun random(
        id: UserId = UserIdMother.random(),
        email: Email = EmailMother.random(),
        profile: UserProfile = UserProfileMother.random(),
        registeredAt: OffsetDateTime = ClockMother.now(),
    ): User = User.restore(id, email, profile, registeredAt)

    fun withoutProfile(
        id: UserId = UserIdMother.random(),
        email: Email = EmailMother.random(),
        registeredAt: OffsetDateTime = ClockMother.now(),
    ): User = random(id = id, email = email, profile = UserProfileMother.notProvided(), registeredAt = registeredAt)
}
