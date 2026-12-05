package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.DetectiveName
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.shared.mother.TestFaker

object JoinedRoleMother {
    fun lead(): JoinedRole = JoinedRole.Lead

    fun display(): JoinedRole = JoinedRole.Display

    fun detective(name: DetectiveName = DetectiveNameMother.random()): JoinedRole = JoinedRole.Detective(name)

    fun random(): JoinedRole =
        when (TestFaker.faker.random.nextInt(0..2)) {
            0 -> lead()
            1 -> display()
            else -> detective()
        }
}
