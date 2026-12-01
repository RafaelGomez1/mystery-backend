package mystery.game.backend.investigation.members.fakes

import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.NameGenerator

class FakeNameGenerator : NameGenerator {
    private val names = ArrayDeque<DetectiveName>()

    fun willReturn(values: List<DetectiveName>) {
        names.addAll(values)
    }

    fun resetFake() {
        names.clear()
    }

    override fun detectiveName(): DetectiveName =
        names.removeFirstOrNull() ?: error("No return value defined for FakeNameGenerator")
}
