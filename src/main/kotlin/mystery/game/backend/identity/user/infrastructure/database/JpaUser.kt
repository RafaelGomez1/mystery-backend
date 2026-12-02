package mystery.game.backend.identity.user.infrastructure.database

import mystery.game.backend.identity.user.domain.Email
import mystery.game.backend.identity.user.domain.GivenName
import mystery.game.backend.identity.user.domain.Surname
import mystery.game.backend.identity.user.domain.User
import mystery.game.backend.identity.user.domain.UserProfile
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "users")
data class JpaUser(
    @Id val id: String,
    val registeredAt: Instant,
    val givenName: String? = null,
    val surname: String? = null,
    val email: String? = null,
)

fun User.toDocument(): JpaUser {
    val provided = profile as? UserProfile.Provided
    return JpaUser(
        id = id.value.toString(),
        registeredAt = registeredAt.toInstant(),
        givenName = provided?.givenName?.value,
        surname = provided?.surname?.value,
        email = provided?.email?.value,
    )
}

fun JpaUser.toDomain(): User =
    User.restore(
        id = UserId.createOrElse(id) { IllegalStateException("Stored user has an invalid id: $id") },
        profile = toProfile(),
        registeredAt = registeredAt.atOffset(ZoneOffset.UTC),
    )

private fun JpaUser.toProfile(): UserProfile {
    if (givenName == null || surname == null || email == null) return UserProfile.NotProvided
    return UserProfile.Provided(
        givenName = GivenName.createOrElse(givenName) { IllegalStateException("Stored user $id has an invalid given name") },
        surname = Surname.createOrElse(surname) { IllegalStateException("Stored user $id has an invalid surname") },
        email = Email.createOrElse(email) { IllegalStateException("Stored user $id has an invalid email") },
    )
}
