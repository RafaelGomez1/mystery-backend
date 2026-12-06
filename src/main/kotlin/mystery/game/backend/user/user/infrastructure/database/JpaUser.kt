package mystery.game.backend.user.user.infrastructure.database

import mystery.game.backend.user.user.domain.Email
import mystery.game.backend.user.user.domain.GivenName
import mystery.game.backend.user.user.domain.Surname
import mystery.game.backend.user.user.domain.User
import mystery.game.backend.user.user.domain.UserProfile
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "users")
data class JpaUser(
    @Id val id: String,
    val registeredAt: Instant,
    @Indexed(unique = true, collation = "{ 'locale': 'en', 'strength': 2 }")
    val email: String,
    val givenName: String? = null,
    val surname: String? = null,
)

fun User.toDocument(): JpaUser {
    val provided = profile as? UserProfile.Provided
    return JpaUser(
        id = id.value.toString(),
        registeredAt = registeredAt.toInstant(),
        email = email.value,
        givenName = provided?.givenName?.value,
        surname = provided?.surname?.value,
    )
}

fun JpaUser.toDomain(): User =
    User.restore(
        id = UserId.createOrElse(id) { IllegalStateException("Stored user has an invalid id: $id") },
        email = Email.createOrElse(email) { IllegalStateException("Stored user $id has an invalid email") },
        profile = toProfile(),
        registeredAt = registeredAt.atOffset(ZoneOffset.UTC),
    )

private fun JpaUser.toProfile(): UserProfile {
    if (givenName == null || surname == null) return UserProfile.NotProvided
    return UserProfile.Provided(
        givenName = GivenName.createOrElse(givenName) { IllegalStateException("Stored user $id has an invalid given name") },
        surname = Surname.createOrElse(surname) { IllegalStateException("Stored user $id has an invalid surname") },
    )
}
