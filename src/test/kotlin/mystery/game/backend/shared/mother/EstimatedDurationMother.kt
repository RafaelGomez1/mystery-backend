package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.EstimatedDuration

object EstimatedDurationMother {
    fun random(): EstimatedDuration = of(TestFaker.faker.random.nextInt(1..1440))

    fun of(minutes: Int): EstimatedDuration = EstimatedDuration.createOrElse(minutes) { error("Invalid test duration: $minutes") }
}
