package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.shared.mother.TestFaker

object MemberRoleMother {
    fun display(): MemberRole = MemberRole.Display

    fun detective(name: DetectiveName = DetectiveNameMother.random()): MemberRole = MemberRole.Detective(name)

    fun random(): MemberRole = if (TestFaker.faker.random.nextBoolean()) display() else detective()
}
