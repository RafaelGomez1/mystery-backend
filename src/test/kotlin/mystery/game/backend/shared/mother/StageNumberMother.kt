package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.StageNumber

object StageNumberMother {
    fun random(): StageNumber = of(TestFaker.faker.random.nextInt(1..50))

    fun of(raw: Int): StageNumber = StageNumber.createOrElse(raw) { error("Invalid test stage number: $raw") }
}
