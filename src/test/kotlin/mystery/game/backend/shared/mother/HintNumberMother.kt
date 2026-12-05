package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.HintNumber

object HintNumberMother {
    fun random(): HintNumber = of(TestFaker.faker.random.nextInt(1..50))

    fun of(raw: Int): HintNumber = HintNumber.createOrElse(raw) { error("Invalid test hint number: $raw") }
}
