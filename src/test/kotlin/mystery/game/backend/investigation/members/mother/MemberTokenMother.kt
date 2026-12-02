package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.shared.mother.TestFaker

object MemberTokenMother {
    fun random(): MemberToken = of(TestFaker.faker.random.nextUUID() + TestFaker.faker.random.nextUUID())

    fun of(raw: String): MemberToken = MemberToken.createOrElse(raw) { error("Invalid test member token") }
}
