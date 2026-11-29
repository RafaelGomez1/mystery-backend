package mystery.game.backend.shared.id

import java.util.UUID

interface IdGenerator {
    fun generateId(): UUID
}
