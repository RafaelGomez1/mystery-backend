package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Intro
import mystery.game.backend.shared.casecontent.StageTitle
import mystery.game.backend.shared.id.StageId

object IntroMother {
    fun random(
        id: StageId = StageIdMother.of("intro-${TestFaker.faker.random.nextInt(0..1_000_000)}"),
        title: StageTitle = StageTitleMother.random(),
    ): Intro = Intro(id, title)
}
