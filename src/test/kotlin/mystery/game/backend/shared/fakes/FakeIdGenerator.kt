package mystery.game.backend.shared.fakes

import mystery.game.backend.shared.id.IdGenerator
import java.util.UUID

class FakeIdGenerator : IdGenerator {

    private val ids = ArrayDeque<UUID>()

    fun generateIds(vararg generatedIds: String) {
        generatedIds.map(UUID::fromString).forEach(ids::addLast)
    }

    fun generateIds(vararg generatedIds: UUID) {
        ids.addAll(generatedIds)
    }

    fun resetFake() {
        ids.clear()
    }

    fun willReturnRandomIds(size: Int = 1) {
        repeat(size) { ids.addLast(UUID.randomUUID()) }
    }

    override fun generateId(): UUID =
        ids.removeFirstOrNull() ?: error("No return value defined for FakeIdGenerator")
}
