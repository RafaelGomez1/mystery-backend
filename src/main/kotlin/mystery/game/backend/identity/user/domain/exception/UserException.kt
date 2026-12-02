package mystery.game.backend.identity.user.domain.exception

sealed class UserException(message: String) : RuntimeException(message)

class InvalidUserId(userId: String) : UserException("Invalid user id: $userId")
