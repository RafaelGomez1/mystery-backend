package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.EventDelay
import mystery.game.backend.shared.mother.TestFaker

object EventDelayMother {
    fun random(): EventDelay = of(TestFaker.faker.random.nextInt(1..600).toLong())

    fun immediate(): EventDelay = of(0)

    fun of(seconds: Long): EventDelay = EventDelay.createOrElse(seconds) { error("Invalid test event delay: $seconds") }
}
