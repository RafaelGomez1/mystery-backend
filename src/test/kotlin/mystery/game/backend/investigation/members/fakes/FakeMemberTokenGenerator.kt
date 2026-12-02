package mystery.game.backend.investigation.members.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator

class FakeMemberTokenGenerator : MemberTokenGenerator {
    private val tokens = ArrayDeque<MemberToken>()

    fun willReturn(value: MemberToken) {
        tokens.addLast(value)
    }

    fun willReturn(values: List<MemberToken>) {
        tokens.addAll(values)
    }

    fun assertUnused(declared: Int) = tokens.size shouldBe declared

    fun resetFake() {
        tokens.clear()
    }

    override fun generate(): MemberToken =
        tokens.removeFirstOrNull() ?: error("No return value defined for FakeMemberTokenGenerator")
}
