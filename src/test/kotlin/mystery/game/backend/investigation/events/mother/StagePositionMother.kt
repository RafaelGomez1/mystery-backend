package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.shared.mother.TestFaker

object StagePositionMother {
    fun intermediate(): StagePosition = StagePosition.Intermediate

    fun last(): StagePosition = StagePosition.Last

    fun random(): StagePosition = if (TestFaker.faker.random.nextBoolean()) intermediate() else last()
}
