package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.StageId
import mystery.game.backend.shared.mother.TestFaker

object StageIdMother {
    fun random(): StageId = of("stage-${TestFaker.faker.random.nextInt(0..100_000)}")

    fun of(raw: String): StageId = StageId.createOrElse(raw) { error("Invalid test stage id: $raw") }
}
