package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.PhoneDelay
import mystery.game.backend.shared.mother.TestFaker

object PhoneDelayMother {
    fun random(): PhoneDelay = of(TestFaker.faker.random.nextInt(0..600).toLong())

    fun of(seconds: Long): PhoneDelay = PhoneDelay.createOrElse(seconds) { error("Invalid test phone delay: $seconds") }
}
