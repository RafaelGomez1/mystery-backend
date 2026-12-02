package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.shared.mother.TestFaker

object MemberRoleMother {
    fun lead(): MemberRole = MemberRole.Lead

    fun display(): MemberRole = MemberRole.Display

    fun detective(name: DetectiveName = DetectiveNameMother.random()): MemberRole = MemberRole.Detective(name)

    fun random(): MemberRole =
        when (TestFaker.faker.random.nextInt(0..2)) {
            0 -> lead()
            1 -> display()
            else -> detective()
        }
}
