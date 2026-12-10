package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Delay
import mystery.game.backend.shared.mother.TestFaker

object DelayMother {
    fun random(): Delay = of(TestFaker.faker.random.nextInt(0..600).toLong())

    fun of(seconds: Long): Delay = Delay.createOrElse(seconds) { error("Invalid test delay: $seconds") }
}
