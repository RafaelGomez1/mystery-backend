package mystery.game.backend.investigation.investigation.fakes

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.DisplayCode

class FakeCodeGenerator : CodeGenerator {
    private val codes = ArrayDeque<DisplayCode>()

    fun willReturn(values: List<DisplayCode>) {
        codes.addAll(values)
    }

    fun willReturn(value: DisplayCode) {
        codes.addLast(value)
    }

    fun resetFake() {
        codes.clear()
    }

    fun assertNoCodesLeft() = codes.shouldBeEmpty()

    fun assertCodesLeft(expected: Int) = codes.size shouldBe expected

    override fun displayCode(): DisplayCode =
        codes.removeFirstOrNull() ?: error("No return value defined for FakeCodeGenerator")
}
