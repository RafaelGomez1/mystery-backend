package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.IntroOutline
import mystery.game.backend.investigation.investigation.domain.StageTitle
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.StageIdMother

object IntroOutlineMother {
    fun random(
        id: StageId = StageIdMother.random(),
        title: StageTitle = StageTitleMother.random(),
    ): IntroOutline = IntroOutline(id, title)
}
