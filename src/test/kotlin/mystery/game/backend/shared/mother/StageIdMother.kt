package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.StageId

object StageIdMother {
    fun random(): StageId = of("stage-${TestFaker.faker.random.nextInt(0..100_000)}")

    fun of(raw: String): StageId = StageId.createOrElse(raw) { error("Invalid test stage id: $raw") }
}
