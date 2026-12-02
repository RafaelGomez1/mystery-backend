package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.StageTitle
import mystery.game.backend.shared.mother.TestFaker

object StageTitleMother {
    fun random(): StageTitle = of("stage title ${TestFaker.faker.random.nextInt(0..1_000_000)}")

    fun of(raw: String): StageTitle = StageTitle.createOrElse(raw) { error("Invalid test stage title: $raw") }
}
