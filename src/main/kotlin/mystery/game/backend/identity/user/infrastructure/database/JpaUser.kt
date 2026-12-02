package mystery.game.backend.identity.user.infrastructure.database

import mystery.game.backend.identity.user.domain.User
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "users")
data class JpaUser(
    @Id val id: String,
    val registeredAt: Instant,
)

fun User.toDocument(): JpaUser = JpaUser(id = id.value.toString(), registeredAt = registeredAt.toInstant())

fun JpaUser.toDomain(): User =
    User.restore(
        id = UserId.createOrElse(id) { IllegalStateException("Stored user has an invalid id: $id") },
        registeredAt = registeredAt.atOffset(ZoneOffset.UTC),
    )
